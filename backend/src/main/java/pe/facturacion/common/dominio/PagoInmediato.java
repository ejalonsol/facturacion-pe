package pe.facturacion.common.dominio;

/**
 * Una venta cobrada o una compra pagada en el mismo momento en que se registra, por el total.
 * Viaja en el evento del comprobante para que tesorería registre el cobro o el pago en la misma transacción.
 *
 * @param numeroOperacion número de la transferencia, del voucher, etc.; opcional
 */
public record PagoInmediato(MedioPago medio, String numeroOperacion) {

    public PagoInmediato {
        if (medio == null) throw new pe.facturacion.common.error.ReglaNegocioException("Indica el medio de pago");
        numeroOperacion = Textos.limpio(numeroOperacion);
        if (numeroOperacion != null && numeroOperacion.length() > 40) {
            throw new pe.facturacion.common.error.ReglaNegocioException("El número de operación tiene como máximo 40 caracteres");
        }
    }
}
