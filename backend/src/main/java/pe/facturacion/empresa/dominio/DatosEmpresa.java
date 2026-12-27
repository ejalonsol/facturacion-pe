package pe.facturacion.empresa.dominio;

import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;

/**
 * Datos editables de una empresa, ya normalizados: los vacíos quedan en null.
 *
 * @param cuentaDetracciones cuenta del Banco de la Nación para las detracciones (SPOT)
 * @param margenVenta        porcentaje sobre el precio de compra con IGV para proponer el precio de venta;
 *                           sin valor, {@link #MARGEN_POR_DEFECTO}
 * @param diasEmisionAtrasada días hacia atrás que admite la fecha de emisión de una venta (0 a 30);
 *                           sin valor, {@link #DIAS_EMISION_POR_DEFECTO}
 */
public record DatosEmpresa(String razonSocial, String nombreComercial, String direccion,
                           String ubigeo, String email, String telefono, String cuentaDetracciones,
                           BigDecimal margenVenta, Integer diasEmisionAtrasada) {

    public static final BigDecimal MARGEN_POR_DEFECTO = new BigDecimal("40.00");
    private static final BigDecimal MARGEN_MAXIMO = new BigDecimal("1000");
    public static final int DIAS_EMISION_POR_DEFECTO = 3;
    public static final int DIAS_EMISION_MAXIMO = 30;

    public DatosEmpresa {
        razonSocial = Textos.obligatorio(razonSocial, "La razón social es obligatoria");
        nombreComercial = Textos.limpio(nombreComercial);
        direccion = Textos.limpio(direccion);
        ubigeo = Textos.limpio(ubigeo);
        email = Textos.limpio(email);
        telefono = Textos.limpio(telefono);
        cuentaDetracciones = Textos.limpio(cuentaDetracciones);
        if (cuentaDetracciones != null && !cuentaDetracciones.matches("[0-9-]{1,20}")) {
            throw new ReglaNegocioException("La cuenta de detracciones tiene solo dígitos y guiones");
        }
        if (margenVenta == null) margenVenta = MARGEN_POR_DEFECTO;
        if (margenVenta.signum() < 0 || margenVenta.compareTo(MARGEN_MAXIMO) > 0) {
            throw new ReglaNegocioException("El margen de venta va de 0 a 1000 %");
        }
        if (margenVenta.stripTrailingZeros().scale() > 2) {
            throw new ReglaNegocioException("El margen de venta tiene como máximo 2 decimales");
        }
        if (diasEmisionAtrasada == null) diasEmisionAtrasada = DIAS_EMISION_POR_DEFECTO;
        if (diasEmisionAtrasada < 0 || diasEmisionAtrasada > DIAS_EMISION_MAXIMO) {
            throw new ReglaNegocioException("Los días de emisión atrasada van de 0 a " + DIAS_EMISION_MAXIMO);
        }
        if (ubigeo != null && !ubigeo.matches("\\d{6}")) {
            throw new ReglaNegocioException("El ubigeo tiene 6 dígitos");
        }
    }
}
