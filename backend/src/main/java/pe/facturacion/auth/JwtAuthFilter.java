package pe.facturacion.auth;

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
import pe.facturacion.common.ApiError;
import pe.facturacion.empresa.EmpresaRepository;
import pe.facturacion.usuario.Rol;
import pe.facturacion.usuario.Usuario;
import pe.facturacion.usuario.UsuarioEmpresa;
import pe.facturacion.usuario.UsuarioEmpresaRepository;
import pe.facturacion.usuario.UsuarioRepository;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lee el access token (Authorization: Bearer) y la empresa activa (X-Empresa-Id),
 * comprueba que el usuario siga activo y que tenga acceso a esa empresa, y deja
 * el {@link AuthUser} en el contexto con sus roles (ROLE_SUPERADMIN, ROLE_ADMIN, ...).
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String HEADER_EMPRESA = "X-Empresa-Id";

    private final JwtService jwt;
    private final UsuarioRepository usuarios;
    private final UsuarioEmpresaRepository accesos;
    private final EmpresaRepository empresas;
    private final ObjectMapper json;

    public JwtAuthFilter(JwtService jwt, UsuarioRepository usuarios, UsuarioEmpresaRepository accesos,
                         EmpresaRepository empresas, ObjectMapper json) {
        this.jwt = jwt;
        this.usuarios = usuarios;
        this.accesos = accesos;
        this.empresas = empresas;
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
        Optional<Usuario> usuario = jwt.validar(header.substring(7)).flatMap(usuarios::findById)
                .filter(Usuario::isActivo);
        if (usuario.isEmpty()) {
            chain.doFilter(req, res); // sin autenticación: la ruta protegida responderá 401
            return;
        }
        Usuario u = usuario.get();

        Long empresaId = null;
        Rol rol = null;
        String empresaHeader = req.getHeader(HEADER_EMPRESA);
        if (empresaHeader != null && !empresaHeader.isBlank()) {
            try {
                empresaId = Long.parseLong(empresaHeader.trim());
            } catch (NumberFormatException e) {
                rechazar(res, 400, "Cabecera X-Empresa-Id no válida");
                return;
            }
            Optional<UsuarioEmpresa> acceso = accesos.findByUsuarioIdAndEmpresaId(u.getId(), empresaId);
            if (acceso.isPresent() && acceso.get().getEmpresa().isActivo()) {
                rol = acceso.get().getRol();
            } else if (u.isSuperadmin() && empresas.existsById(empresaId)) {
                rol = Rol.ADMIN; // el superadministrador administra cualquier empresa
            } else {
                rechazar(res, 403, "No tienes acceso a esta empresa");
                return;
            }
        }

        List<GrantedAuthority> roles = new ArrayList<>();
        if (u.isSuperadmin()) roles.add(new SimpleGrantedAuthority("ROLE_SUPERADMIN"));
        if (rol != null) roles.add(new SimpleGrantedAuthority("ROLE_" + rol.name()));

        AuthUser principal = new AuthUser(u.getId(), u.getEmail(), u.getNombre(), u.isSuperadmin(), empresaId, rol);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, roles));
        chain.doFilter(req, res);
    }

    private void rechazar(HttpServletResponse res, int status, String mensaje) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getOutputStream(), new ApiError(status, mensaje, null));
    }
}
