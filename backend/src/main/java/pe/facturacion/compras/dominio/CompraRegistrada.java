package pe.facturacion.compras.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Evento de dominio: se registró una compra. Inventario lo procesa en la misma transacción (entradas al
 * almacén); si falla, la compra no se registra.
 *
 * @param entradas solo los productos que controlan stock
 */
public record CompraRegistrada(Long compraId, Long almacenId, LocalDate fecha, String referencia,
                               List<Entrada> entradas) {

    /** @param costoUnitario en soles, sin el IGV que es crédito fiscal */
    public record Entrada(Long productoId, BigDecimal cantidad, BigDecimal costoUnitario) {}
}
