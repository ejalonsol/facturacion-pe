package pe.facturacion.ventas.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/** Motivo de una nota de débito (catálogo 10 de SUNAT). Solo suma importes: no mueve stock. */
public enum MotivoNotaDebito implements CodigoSunat {
    INTERESES("01", "Intereses por mora"),
    AUMENTO_VALOR("02", "Aumento en el valor"),
    PENALIDADES("03", "Penalidades u otros conceptos");

    private final String codigo;
    private final String descripcion;

    MotivoNotaDebito(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<MotivoNotaDebito> {
        public Conversor() { super(MotivoNotaDebito.class); }
    }
}
