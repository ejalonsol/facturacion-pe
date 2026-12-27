package pe.facturacion.tesoreria.dominio;

/** Un cobro a un cliente o un pago a un proveedor. */
public enum TipoOperacion {
    COBRO("cobro"), PAGO("pago");

    private final String nombre;

    TipoOperacion(String nombre) {
        this.nombre = nombre;
    }

    /** En minúsculas, para los mensajes. */
    public String nombre() { return nombre; }

    public TipoCuenta cuenta() {
        return this == COBRO ? TipoCuenta.COBRAR : TipoCuenta.PAGAR;
    }

    public TipoAbono abono() {
        return this == COBRO ? TipoAbono.COBRO : TipoAbono.PAGO;
    }
}
