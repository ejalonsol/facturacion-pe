package pe.facturacion.catalogo.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Productos, categorías e imágenes: todos los roles los ven; los crea y edita ALMACEN
 * (además de ADMIN y el superadministrador).
 */
@Component
public class PoliticaCatalogo {

    public void comprobarEdicion(UsuarioActual u) {
        if (!u.puede(Rol.ALMACEN)) throw new PermisoDenegadoException("Solo Almacén o un administrador editan el catálogo");
    }
}
