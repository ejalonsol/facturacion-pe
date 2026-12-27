package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Regla del precio de venta: el precio de compra con IGV más el margen de la empresa (40 % por defecto).
 * Comprado a S/ 118,00 con IGV y margen 40 %: se vende a S/ 165,20 con IGV. Al registrar la compra se
 * propone este precio y la persona puede cambiarlo.
 */
public final class PrecioVenta {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private PrecioVenta() {}

    /**
     * @param precioCompraConIgv precio unitario de compra, IGV incluido
     * @param margenPorcentaje   margen sobre el costo, por ejemplo 40 para 40 %
     * @return precio de venta con IGV, redondeado a céntimos (HALF_UP)
     */
    public static BigDecimal desdeCompra(BigDecimal precioCompraConIgv, BigDecimal margenPorcentaje) {
        if (precioCompraConIgv == null || precioCompraConIgv.signum() < 0) {
            throw new ReglaNegocioException("El precio de compra no puede ser negativo");
        }
        if (margenPorcentaje == null || margenPorcentaje.signum() < 0) {
            throw new ReglaNegocioException("El margen no puede ser negativo");
        }
        BigDecimal factor = BigDecimal.ONE.add(margenPorcentaje.divide(CIEN));
        return precioCompraConIgv.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }
}
