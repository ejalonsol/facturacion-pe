package pe.facturacion.common.seguridad;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Optional;

/**
 * Usuario y empresa de la petición en curso. Se inyecta en los servicios en lugar de
 * leer un contexto estático; es la única clase (junto con el filtro que lo rellena)
 * que toca {@link SecurityContextHolder}, y ArchUnit lo comprueba.
 */
@Component
public class ContextoUsuario {

    public Optional<UsuarioActual> usuarioOpcional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof UsuarioActual u ? Optional.of(u) : Optional.empty();
    }

    public UsuarioActual usuario() {
        return usuarioOpcional().orElseThrow(() -> new NoAutenticadoException("Sesión no válida"));
    }

    /** Empresa activa; falla si la petición no la indica. */
    public Long empresaId() {
        Long id = usuario().empresaId();
        if (id == null) throw new ReglaNegocioException("Selecciona una empresa (cabecera X-Empresa-Id)");
        return id;
    }
}
