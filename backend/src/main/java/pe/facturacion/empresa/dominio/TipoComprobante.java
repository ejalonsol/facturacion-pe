package pe.facturacion.empresa.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/**
 * Tipo de comprobante (catálogo 01 de SUNAT) y el formato de sus series:
 * facturas F###, boletas B###, y las notas usan la letra del comprobante que modifican.
 */
public enum TipoComprobante implements CodigoSunat {
    FACTURA("01", "Factura", "F[A-Z0-9]{3}", "La serie de factura empieza por F y tiene 4 caracteres (F001)"),
    BOLETA("03", "Boleta de venta", "B[A-Z0-9]{3}", "La serie de boleta empieza por B y tiene 4 caracteres (B001)"),
    NOTA_CREDITO("07", "Nota de crédito", "[FB][A-Z0-9]{3}", "La serie de una nota empieza por F o B y tiene 4 caracteres"),
    NOTA_DEBITO("08", "Nota de débito", "[FB][A-Z0-9]{3}", "La serie de una nota empieza por F o B y tiene 4 caracteres");

    private final String codigo;
    private final String descripcion;
    private final String patronSerie;
    private final String errorSerie;

    TipoComprobante(String codigo, String descripcion, String patronSerie, String errorSerie) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.patronSerie = patronSerie;
        this.errorSerie = errorSerie;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    boolean serieValida(String serie) { return serie != null && serie.matches(patronSerie); }
    String errorSerie() { return errorSerie; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<TipoComprobante> {
        public Conversor() { super(TipoComprobante.class); }
    }
}
