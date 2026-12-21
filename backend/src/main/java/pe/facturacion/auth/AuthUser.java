package pe.facturacion.auth;

import pe.facturacion.usuario.Rol;

/**
 * Usuario autenticado de la petición actual.
 *
 * @param empresaId empresa activa (cabecera X-Empresa-Id), o null si no se envió
 * @param rol       rol del usuario en la empresa activa, o null
 */
public record AuthUser(Long id, String email, String nombre, boolean superadmin, Long empresaId, Rol rol) {

    /** Superadministrador o ADMIN de la empresa activa. */
    public boolean esAdminEmpresa() {
        return superadmin || rol == Rol.ADMIN;
    }
}
