package pe.facturacion.tesoreria.dominio;

/** Por cobrar (a un cliente) o por pagar (a un proveedor). */
public enum TipoCuenta {
    COBRAR, PAGAR;

    /** La operación que reduce una cuenta de este tipo. */
    public TipoOperacion operacion() {
        return this == COBRAR ? TipoOperacion.COBRO : TipoOperacion.PAGO;
    }
}
