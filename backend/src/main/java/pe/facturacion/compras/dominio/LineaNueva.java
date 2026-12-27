package pe.facturacion.compras.dominio;

import pe.facturacion.catalogo.dominio.AfectacionIgv;

import java.math.BigDecimal;

/**
 * Línea tal como la escribe quien registra la compra, con los datos del producto ya leídos.
 *
 * @param precioUnitario precio de compra con IGV, en la moneda del comprobante
 * @param precioVenta    precio de venta con IGV en soles que escribió quien compra; null para usar el propuesto
 */
public record LineaNueva(Long productoId, String codigo, String descripcion, AfectacionIgv afectacion,
                         boolean controlaStock, BigDecimal cantidad, BigDecimal precioUnitario,
                         BigDecimal precioVenta) {}
