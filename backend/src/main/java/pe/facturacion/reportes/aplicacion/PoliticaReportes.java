package pe.facturacion.reportes.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Permisos de los informes (además de ADMIN y el superadministrador, que pueden todo): los registros de
 * SUNAT son de Contabilidad. El resumen del día muestra a cada rol solo lo que puede ver en su módulo.
 */
@Component
public class PoliticaReportes {

    public void comprobarRegistros(UsuarioActual u) {
        if (!u.puede(Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Contabilidad ve los registros de SUNAT");
    }

    /** Ventas del día y del mes, cobros y cuentas por cobrar. */
    public boolean veVentas(UsuarioActual u) {
        return u.puede(Rol.VENDEDOR, Rol.CONTADOR);
    }

    /** Pagos y cuentas por pagar. */
    public boolean vePagos(UsuarioActual u) {
        return u.puede(Rol.CONTADOR);
    }
}
