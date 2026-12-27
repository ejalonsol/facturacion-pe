package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;

/**
 * Línea pedida, con su concepto ya resuelto. En una nota, lineaOrigen es la línea del comprobante que
 * modifica (null: un concepto libre, como un descuento global).
 */
public record LineaNueva(Concepto concepto, BigDecimal cantidad, BigDecimal precioUnitario, Integer lineaOrigen) {

    public static LineaNueva de(Concepto concepto, BigDecimal cantidad, BigDecimal precioUnitario) {
        return new LineaNueva(concepto, cantidad, precioUnitario, null);
    }
}
