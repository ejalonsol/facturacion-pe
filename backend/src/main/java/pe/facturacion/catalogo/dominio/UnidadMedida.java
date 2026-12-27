package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/** Unidad de medida (catálogo 03 de SUNAT, las de uso habitual). */
public enum UnidadMedida implements CodigoSunat {
    UNIDAD("NIU", "Unidad"),
    SERVICIO("ZZ", "Servicio"),
    KILOGRAMO("KGM", "Kilogramo"),
    GRAMO("GRM", "Gramo"),
    LITRO("LTR", "Litro"),
    GALON("GLL", "Galón"),
    METRO("MTR", "Metro"),
    METRO_CUADRADO("MTK", "Metro cuadrado"),
    CAJA("BX", "Caja"),
    PAQUETE("PK", "Paquete"),
    DOCENA("DZN", "Docena");

    private final String codigo;
    private final String descripcion;

    UnidadMedida(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<UnidadMedida> {
        public Conversor() { super(UnidadMedida.class); }
    }
}
