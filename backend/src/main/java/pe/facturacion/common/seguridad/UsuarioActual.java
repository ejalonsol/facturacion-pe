package pe.facturacion.common.seguridad;

/**
 * Usuario autenticado de la petición actual.
 *
 * @param empresaId empresa activa (cabecera X-Empresa-Id), o null si no se envió
 * @param rol       rol del usuario en la empresa activa, o null
 */
public record UsuarioActual(Long id, String email, String nombre, boolean superadmin, Long empresaId, Rol rol) {

    /** Superadministrador o ADMIN de la empresa activa. */
    public boolean esAdminEmpresa() {
        return superadmin || (empresaId != null && rol == Rol.ADMIN);
    }

    /**
     * Tiene alguno de esos roles en la empresa activa. El superadministrador y el ADMIN
     * pueden todo dentro de la empresa, así que siempre cumplen.
     */
    public boolean puede(Rol... roles) {
        if (superadmin || rol == Rol.ADMIN) return true;
        if (rol == null) return false;
        for (Rol r : roles) if (r == rol) return true;
        return false;
    }

    /** Puede actuar sobre esa empresa: es el superadministrador o es la empresa activa. */
    public boolean alcanza(Long otraEmpresaId) {
        return superadmin || (otraEmpresaId != null && otraEmpresaId.equals(empresaId));
    }
}
