package pe.facturacion.ventas.dominio;

import java.time.LocalDate;
import java.util.List;

/**
 * Se emitió una nota de crédito que devuelve mercadería: inventario la reingresa al almacén de la venta,
 * al costo con que salió, en la misma transacción.
 */
public record NotaCreditoEmitida(Long notaId, Long comprobanteId, Long almacenId, LocalDate fecha, String referencia,
                                 List<ComprobanteEmitido.Producto> devoluciones) {}
