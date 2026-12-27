package pe.facturacion.ventas.dominio;

import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;

/**
 * Lo que se vende en una línea: un producto del catálogo, o un concepto libre de una nota
 * (un descuento, un interés), que no tiene producto ni mueve stock.
 */
public record Concepto(Long productoId, String codigo, String descripcion, String unidad, AfectacionIgv afectacion,
                       boolean controlaStock, CodigoDetraccion detraccion) {

    /** Unidad del catálogo 03 para servicios y conceptos. */
    public static final String UNIDAD_SERVICIO = "ZZ";

    public static Concepto libre(String descripcion, AfectacionIgv afectacion) {
        return new Concepto(null, null, descripcion, UNIDAD_SERVICIO, afectacion, false, null);
    }
}
