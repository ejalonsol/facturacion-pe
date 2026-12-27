package pe.facturacion.tesoreria.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.dominio.TipoOperacion;

/**
 * Permisos de cobros y pagos (además de ADMIN y el superadministrador, que pueden todo): Ventas y
 * Contabilidad ven las cuentas por cobrar y registran cobros; solo Contabilidad ve las cuentas por pagar y
 * registra pagos.
 */
@Component
public class PoliticaTesoreria {

    public void comprobar(UsuarioActual u, TipoCuenta tipo) {
        if (tipo == TipoCuenta.COBRAR) {
            if (!u.puede(Rol.VENDEDOR, Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Ventas o Contabilidad gestionan los cobros");
        } else if (!u.puede(Rol.CONTADOR)) {
            throw new PermisoDenegadoException("Solo Contabilidad gestiona los pagos a proveedores");
        }
    }

    public void comprobar(UsuarioActual u, TipoOperacion tipo) {
        comprobar(u, tipo.cuenta());
    }
}
