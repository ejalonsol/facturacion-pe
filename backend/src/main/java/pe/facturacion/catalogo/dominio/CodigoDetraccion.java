package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/**
 * Bienes y servicios sujetos a detracción (catálogo 54 de SUNAT, los más frecuentes).
 * Los porcentajes y el umbral se aplican en la fase de ventas.
 */
public enum CodigoDetraccion implements CodigoSunat {
    RECURSOS_HIDROBIOLOGICOS("004", "Recursos hidrobiológicos"),
    INTERMEDIACION_LABORAL("012", "Intermediación laboral y tercerización"),
    ARRENDAMIENTO("019", "Arrendamiento de bienes muebles"),
    MANTENIMIENTO("020", "Mantenimiento y reparación de bienes muebles"),
    OTROS_SERVICIOS_EMPRESARIALES("022", "Otros servicios empresariales"),
    TRANSPORTE_CARGA("027", "Servicio de transporte de carga"),
    CONSTRUCCION("030", "Contratos de construcción"),
    DEMAS_SERVICIOS("037", "Demás servicios gravados con el IGV");

    private final String codigo;
    private final String descripcion;

    CodigoDetraccion(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<CodigoDetraccion> {
        public Conversor() { super(CodigoDetraccion.class); }
    }
}
