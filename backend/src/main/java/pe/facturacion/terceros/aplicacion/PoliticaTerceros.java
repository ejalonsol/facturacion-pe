package pe.facturacion.terceros.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Todos los roles ven clientes y proveedores. Los clientes los editan VENDEDOR y CONTADOR;
 * los proveedores, ALMACEN y CONTADOR (además de ADMIN y el superadministrador).
 */
@Component
public class PoliticaTerceros {

    public void comprobarEdicionClientes(UsuarioActual u) {
        if (!u.puede(Rol.VENDEDOR, Rol.CONTADOR)) {
            throw new PermisoDenegadoException("Solo Ventas, Contabilidad o un administrador editan clientes");
        }
    }

    public void comprobarEdicionProveedores(UsuarioActual u) {
        if (!u.puede(Rol.ALMACEN, Rol.CONTADOR)) {
            throw new PermisoDenegadoException("Solo Almacén, Contabilidad o un administrador editan proveedores");
        }
    }
}
