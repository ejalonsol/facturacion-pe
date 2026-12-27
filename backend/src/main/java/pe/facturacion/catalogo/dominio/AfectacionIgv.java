package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/**
 * Tipo de afectación del IGV por defecto del producto (catálogo 07 de SUNAT).
 * El cálculo de cada tipo llega en la fase de ventas (Strategy).
 */
public enum AfectacionIgv implements CodigoSunat {
    GRAVADO("10", "Gravado"),
    EXONERADO("20", "Exonerado"),
    INAFECTO("30", "Inafecto"),
    EXPORTACION("40", "Exportación");

    private final String codigo;
    private final String descripcion;

    AfectacionIgv(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<AfectacionIgv> {
        public Conversor() { super(AfectacionIgv.class); }
    }
}
