package pe.facturacion.compras.dominio;

import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Evento de dominio: una compra registrada es una deuda con el proveedor. Tesorería abre la cuenta por
 * pagar en la misma transacción y, si se pagó al contado, registra también el pago.
 *
 * @param pago null si la compra queda pendiente de pago
 */
public record CompraPorPagar(Long compraId, String tipoComprobante, String referencia, Long proveedorId,
                             TipoDocumento proveedorTipoDocumento, String proveedorDocumento, String proveedorNombre,
                             Moneda moneda, LocalDate fechaEmision, LocalDate fechaVencimiento, BigDecimal total,
                             PagoInmediato pago) {}
