package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Datos editables de un producto, ya normalizados y validados. El precio de venta no está aquí: lo fija
 * cada compra (ver {@link PrecioVenta}).
 */
public record DatosProducto(String codigo, String descripcion, UnidadMedida unidad, AfectacionIgv afectacion,
                            boolean controlaStock, BigDecimal stockMinimo,
                            CodigoDetraccion detraccion) {

    public DatosProducto {
        codigo = Textos.obligatorio(codigo, "El código es obligatorio").toUpperCase(Locale.ROOT);
        if (codigo.length() > 30) throw new ReglaNegocioException("El código tiene como máximo 30 caracteres");
        descripcion = Textos.obligatorio(descripcion, "La descripción es obligatoria");
        if (descripcion.length() > 250) throw new ReglaNegocioException("La descripción tiene como máximo 250 caracteres");
        if (unidad == null) throw new ReglaNegocioException("Indica la unidad de medida");
        if (afectacion == null) throw new ReglaNegocioException("Indica la afectación del IGV");
        if (stockMinimo != null && stockMinimo.signum() < 0) {
            throw new ReglaNegocioException("El stock mínimo no puede ser negativo");
        }
        // Un servicio no tiene existencias.
        if (unidad == UnidadMedida.SERVICIO) controlaStock = false;
        if (!controlaStock) stockMinimo = null;
    }
}
