package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos de una factura o boleta ya resueltos por la aplicación: número asignado, cliente copiado y
 * tipo de cambio del día.
 */
public record CabeceraVenta(TipoComprobante tipo, String serie, int numero, LocalDate fechaEmision,
                            ClienteComprobante cliente, Moneda moneda, BigDecimal tipoCambio, Long almacenId,
                            FormaPago formaPago, Long cotizacionId, String observacion) {}
