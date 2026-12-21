package pe.facturacion.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import pe.facturacion.common.ApiException;

/** Acceso al usuario y a la empresa activa de la petición en curso. */
public final class Current {

    private Current() {}

    public static AuthUser user() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser u) return u;
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Sesión no válida");
    }

    /** Empresa activa; falla si la petición no la indica. Todo dato de negocio se filtra por ella. */
    public static Long empresaId() {
        Long id = user().empresaId();
        if (id == null) throw ApiException.invalido("Selecciona una empresa (cabecera X-Empresa-Id)");
        return id;
    }
}
