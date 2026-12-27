package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;

/**
 * Importes de una línea: valor unitario sin IGV (10 decimales), valor de venta, IGV e importe (2 decimales).
 * Siempre valorVenta + igv = importe.
 */
public record ImportesLinea(BigDecimal valorUnitario, BigDecimal valorVenta, BigDecimal igv, BigDecimal importe) {}
