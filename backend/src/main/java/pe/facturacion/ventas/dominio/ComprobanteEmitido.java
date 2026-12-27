package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Se emitió una factura o boleta: inventario descuenta las salidas en la misma transacción. */
public record ComprobanteEmitido(Long comprobanteId, Long almacenId, LocalDate fecha, String referencia,
                                 List<Producto> salidas) {

    public record Producto(Long productoId, BigDecimal cantidad) {}
}
