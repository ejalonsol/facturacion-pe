package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Evento de dominio: una factura, boleta o nota de débito emitida es una deuda del cliente. Tesorería abre la
 * cuenta por cobrar en la misma transacción y, si se cobró al emitirla, registra también el cobro.
 *
 * @param importe lo que paga el cliente: el total menos la detracción
 * @param vencimientos una por cuota al crédito; una sola, en la fecha de emisión, al contado
 * @param cobro null si queda pendiente de cobro
 */
public record VentaPorCobrar(Long comprobanteId, String tipoComprobante, String referencia, Long clienteId,
                             TipoDocumento clienteTipoDocumento, String clienteDocumento, String clienteNombre,
                             Moneda moneda, LocalDate fechaEmision, BigDecimal importe,
                             List<Vencimiento> vencimientos, PagoInmediato cobro) {

    public record Vencimiento(LocalDate fecha, BigDecimal monto) {}
}
