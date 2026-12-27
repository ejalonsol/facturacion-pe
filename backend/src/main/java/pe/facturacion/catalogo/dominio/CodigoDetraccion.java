package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Converter;

import java.math.BigDecimal;
import pe.facturacion.common.dominio.CodigoSunat;

/**
 * Bienes y servicios sujetos a detracción (catálogo 54 de SUNAT, los más frecuentes), con el porcentaje
 * y el importe mínimo de la operación (en soles) a partir del cual aplica, según el régimen del SPOT
 * (R. S. 183-2004/SUNAT y modificatorias; transporte de carga, R. S. 073-2006/SUNAT). Se revisan con la
 * normativa vigente en la fase 7.
 */
public enum CodigoDetraccion implements CodigoSunat {
    RECURSOS_HIDROBIOLOGICOS("004", "Recursos hidrobiológicos", "4", "700"),
    INTERMEDIACION_LABORAL("012", "Intermediación laboral y tercerización", "12", "700"),
    ARRENDAMIENTO("019", "Arrendamiento de bienes muebles", "10", "700"),
    MANTENIMIENTO("020", "Mantenimiento y reparación de bienes muebles", "12", "700"),
    OTROS_SERVICIOS_EMPRESARIALES("022", "Otros servicios empresariales", "12", "700"),
    TRANSPORTE_CARGA("027", "Servicio de transporte de carga", "4", "400"),
    CONSTRUCCION("030", "Contratos de construcción", "4", "700"),
    DEMAS_SERVICIOS("037", "Demás servicios gravados con el IGV", "12", "700");

    private final String codigo;
    private final String descripcion;
    private final BigDecimal porcentaje;
    private final BigDecimal umbral;

    CodigoDetraccion(String codigo, String descripcion, String porcentaje, String umbral) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.porcentaje = new BigDecimal(porcentaje);
        this.umbral = new BigDecimal(umbral);
    }

    /** Porcentaje sobre el importe total de la operación. */
    public BigDecimal porcentaje() { return porcentaje; }

    /** La detracción aplica si el importe total, en soles, es mayor que este monto. */
    public BigDecimal umbral() { return umbral; }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<CodigoDetraccion> {
        public Conversor() { super(CodigoDetraccion.class); }
    }
}
