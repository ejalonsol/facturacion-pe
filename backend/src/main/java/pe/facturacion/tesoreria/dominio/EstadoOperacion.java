package pe.facturacion.tesoreria.dominio;

/** Un cobro o un pago registrado no se edita: se anula y se registra de nuevo. */
public enum EstadoOperacion { VIGENTE, ANULADA }
