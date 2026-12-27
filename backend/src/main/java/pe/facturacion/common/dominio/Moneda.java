package pe.facturacion.common.dominio;

import jakarta.persistence.Converter;

/** Moneda de un comprobante (catálogo 02 de SUNAT, ISO 4217). */
public enum Moneda implements CodigoSunat {
    SOLES("PEN", "Soles"),
    DOLARES("USD", "Dólares");

    private final String codigo;
    private final String descripcion;

    Moneda(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<Moneda> {
        public Conversor() { super(Moneda.class); }
    }
}
