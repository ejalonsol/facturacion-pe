package pe.facturacion.usuario.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.usuario.dominio.Usuario;

/**
 * Quién puede gestionar a quién.
 * <ul>
 *   <li>Superadministrador: todos los usuarios y todas las empresas; puede crear otros superadministradores.</li>
 *   <li>ADMIN de una empresa: solo los usuarios de la empresa activa y solo su rol en ella.</li>
 *   <li>Nadie puede desactivarse ni quitarse a sí mismo el permiso con el que administra.</li>
 * </ul>
 */
@Component
public class PoliticaGestionUsuarios {

    public void comprobarGestor(UsuarioActual yo) {
        if (!yo.esAdminEmpresa()) throw new PermisoDenegadoException("Solo los administradores gestionan usuarios");
    }

    /**
     * @param enEmpresaActiva si el usuario objetivo tiene acceso a la empresa activa de quien consulta
     */
    public void comprobarAlcance(UsuarioActual yo, Usuario objetivo, boolean enEmpresaActiva) {
        if (yo.superadmin()) return;
        if (objetivo.isSuperadmin()) throw new PermisoDenegadoException("No puedes modificar a un superadministrador");
        // Para un ADMIN, los usuarios de otras empresas no existen.
        if (!enEmpresaActiva) throw new NoEncontradoException("Usuario");
    }

    public void comprobarCrearSuperadmin(UsuarioActual yo) {
        if (!yo.superadmin()) throw new PermisoDenegadoException("Solo un superadministrador puede crear otro");
    }

    public void comprobarCambioSuperadmin(UsuarioActual yo, boolean soyYo) {
        if (!yo.superadmin()) throw new PermisoDenegadoException("Solo un superadministrador puede cambiar ese permiso");
        if (soyYo) throw new ReglaNegocioException("No puedes quitarte tu propio permiso de superadministrador");
    }

    public void comprobarEmpresaAsignable(UsuarioActual yo, Long empresaId) {
        if (!yo.alcanza(empresaId)) {
            throw new PermisoDenegadoException("Solo puedes asignar roles en la empresa con la que estás trabajando");
        }
    }

    public void comprobarDesactivacion(boolean soyYo) {
        if (soyYo) throw new ReglaNegocioException("No puedes desactivar tu propio usuario");
    }

    /** Un ADMIN que se edita a sí mismo no puede perder su rol de administrador. */
    public void comprobarCambioDeRol(UsuarioActual yo, boolean soyYo, Rol actual, Rol nuevo) {
        if (soyYo && !yo.superadmin() && actual == Rol.ADMIN && nuevo != Rol.ADMIN) {
            throw new ReglaNegocioException("No puedes quitarte tu propio rol de administrador");
        }
    }
}
