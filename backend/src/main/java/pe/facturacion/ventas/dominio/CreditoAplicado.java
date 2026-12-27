package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Evento de dominio: una nota de crédito reduce lo que debe el cliente por el comprobante que modifica. */
public record CreditoAplicado(Long notaId, Long comprobanteId, LocalDate fecha, BigDecimal monto) {}
