package pe.facturacion.common.dominio;

import jakarta.persistence.Converter;

/** Medio de pago de un cobro o un pago (catálogo 59 de SUNAT, los que usa una empresa pequeña). */
public enum MedioPago implements CodigoSunat {
    EFECTIVO("008", "Efectivo"),
    DEPOSITO("001", "Depósito en cuenta"),
    TRANSFERENCIA("003", "Transferencia de fondos"),
    TARJETA_DEBITO("005", "Tarjeta de débito"),
    TARJETA_CREDITO("006", "Tarjeta de crédito"),
    CHEQUE("007", "Cheque"),
    /** Yape, Plin y otras billeteras digitales: «otros medios de pago» para SUNAT. */
    BILLETERA("999", "Billetera digital (Yape, Plin)");

    private final String codigo;
    private final String descripcion;

    MedioPago(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<MedioPago> {
        public Conversor() { super(MedioPago.class); }
    }
}
