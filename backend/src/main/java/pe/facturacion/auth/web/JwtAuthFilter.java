package pe.facturacion.auth.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.facturacion.auth.aplicacion.ResolutorAcceso;
import pe.facturacion.auth.aplicacion.ResolutorAcceso.Autenticado;
import pe.facturacion.auth.aplicacion.ResolutorAcceso.SinAccesoAEmpresa;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.common.web.ApiError;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lee el access token (Authorization: Bearer) y la empresa activa (X-Empresa-Id) y deja el
 * {@link UsuarioActual} en el contexto de seguridad con sus roles (ROLE_SUPERADMIN, ROLE_ADMIN, ...).
 * Las decisiones las toma {@link ResolutorAcceso}.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String HEADER_EMPRESA = "X-Empresa-Id";

    private final ResolutorAcceso resolutor;
    private final ObjectMapper json;

    public JwtAuthFilter(ResolutorAcceso resolutor, ObjectMapper json) {
        this.resolutor = resolutor;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(req, res);
            return;
        }
        Long empresaId = null;
        String empresaHeader = req.getHeader(HEADER_EMPRESA);
        if (empresaHeader != null && !empresaHeader.isBlank()) {
            try {
                empresaId = Long.parseLong(empresaHeader.trim());
            } catch (NumberFormatException e) {
                rechazar(res, 400, "Cabecera X-Empresa-Id no válida");
                return;
            }
        }

        switch (resolutor.resolver(header.substring(7), empresaId)) {
            case Autenticado a -> autenticar(a.usuario());
            case SinAccesoAEmpresa s -> {
                rechazar(res, 403, "No tienes acceso a esta empresa");
                return;
            }
            default -> { } // anónimo: la ruta protegida responderá 401
        }
        chain.doFilter(req, res);
    }

    private static void autenticar(UsuarioActual u) {
        List<GrantedAuthority> roles = new ArrayList<>();
        if (u.superadmin()) roles.add(new SimpleGrantedAuthority("ROLE_SUPERADMIN"));
        if (u.rol() != null) roles.add(new SimpleGrantedAuthority("ROLE_" + u.rol().name()));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u, null, roles));
    }

    private void rechazar(HttpServletResponse res, int status, String mensaje) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getOutputStream(), new ApiError(status, mensaje, null));
    }
}
