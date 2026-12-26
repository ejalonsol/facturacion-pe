package pe.facturacion.empresa.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Quién puede hacer qué con las empresas.
 * <ul>
 *   <li>Superadministrador: todas las empresas, crearlas, cambiar su RUC y activarlas o desactivarlas.</li>
 *   <li>ADMIN: solo ver y editar los datos de la empresa activa.</li>
 * </ul>
 */
@Component
public class PoliticaEmpresa {

    public void comprobarGestionGlobal(UsuarioActual u) {
        if (!u.superadmin()) throw new PermisoDenegadoException("Solo el superadministrador gestiona todas las empresas");
    }

    public void comprobarAdministrar(UsuarioActual u, Long empresaId) {
        if (!(u.esAdminEmpresa() && u.alcanza(empresaId))) {
            throw new PermisoDenegadoException("No tienes permiso sobre esta empresa");
        }
    }

    public void comprobarCambioRuc(UsuarioActual u) {
        if (!u.superadmin()) throw new PermisoDenegadoException("Solo el superadministrador puede cambiar el RUC");
    }

    public void comprobarCambioEstado(UsuarioActual u) {
        if (!u.superadmin()) {
            throw new PermisoDenegadoException("Solo el superadministrador puede activar o desactivar empresas");
        }
    }
}
