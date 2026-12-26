package pe.facturacion.usuario.aplicacion;

import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.empresa.aplicacion.EmpresaResumen;

import java.util.Comparator;

/** Acceso de un usuario a una empresa, con los datos de la empresa para mostrar. */
public record AccesoDetalle(Long empresaId, String ruc, String razonSocial, String nombreComercial,
                            boolean empresaActiva, Rol rol) {

    public static final Comparator<AccesoDetalle> POR_RAZON_SOCIAL =
            Comparator.comparing(AccesoDetalle::razonSocial, String.CASE_INSENSITIVE_ORDER);

    public static AccesoDetalle de(EmpresaResumen e, Rol rol) {
        return new AccesoDetalle(e.id(), e.ruc(), e.razonSocial(), e.nombreComercial(), e.activa(), rol);
    }
}
