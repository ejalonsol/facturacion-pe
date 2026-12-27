package pe.facturacion.tesoreria.dominio;

/** Una cuenta se anula con el comprobante que la originó. Pagada o pendiente se deduce del saldo. */
public enum EstadoCuenta { VIGENTE, ANULADA }
