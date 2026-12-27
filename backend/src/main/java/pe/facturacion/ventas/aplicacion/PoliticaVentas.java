package pe.facturacion.ventas.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Permisos de ventas (además de ADMIN y el superadministrador, que pueden todo):
 * Ventas cotiza y emite facturas y boletas; Contabilidad emite notas y anula; ambos ven los comprobantes.
 */
@Component
public class PoliticaVentas {

    public void comprobarConsulta(UsuarioActual u) {
        if (!u.puede(Rol.VENDEDOR, Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Ventas o Contabilidad ven los comprobantes de venta");
    }

    public void comprobarEmision(UsuarioActual u) {
        if (!u.puede(Rol.VENDEDOR)) throw new PermisoDenegadoException("Solo Ventas emite facturas y boletas");
    }

    public void comprobarNotasYAnulacion(UsuarioActual u) {
        if (!u.puede(Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Contabilidad emite notas y anula comprobantes");
    }

    public void comprobarCotizaciones(UsuarioActual u) {
        if (!u.puede(Rol.VENDEDOR)) throw new PermisoDenegadoException("Solo Ventas gestiona cotizaciones");
    }
}
