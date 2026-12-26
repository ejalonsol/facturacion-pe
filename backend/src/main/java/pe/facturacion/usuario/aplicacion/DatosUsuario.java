package pe.facturacion.usuario.aplicacion;

import pe.facturacion.common.seguridad.Rol;

import java.util.List;

/**
 * Comando de alta o edición de un usuario.
 *
 * @param password   en la edición, vacío deja la contraseña como está
 * @param activo     null mantiene el valor actual (en el alta, activo)
 * @param superadmin null mantiene el valor actual (en el alta, no)
 * @param accesos    lista completa de empresas y roles; un ADMIN solo puede tocar la empresa activa
 * @param version    versión que el cliente editó; null no comprueba
 */
public record DatosUsuario(String nombre, String email, String password, Boolean activo, Boolean superadmin,
                           List<AsignacionRol> accesos, Long version) {

    public record AsignacionRol(Long empresaId, Rol rol) {}
}
