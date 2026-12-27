package pe.facturacion.compras.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/** Comprobantes de proveedor que se registran (catálogo 01 de SUNAT). */
public enum TipoComprobanteCompra implements CodigoSunat {
    FACTURA("01", "Factura", true),
    BOLETA("03", "Boleta de venta", false);

    private final String codigo;
    private final String descripcion;
    private final boolean creditoFiscal;

    TipoComprobanteCompra(String codigo, String descripcion, boolean creditoFiscal) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.creditoFiscal = creditoFiscal;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    /** El IGV de una factura es crédito fiscal (va al Registro de Compras); el de una boleta no. El costo lleva el IGV en ambas. */
    public boolean daCreditoFiscal() { return creditoFiscal; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<TipoComprobanteCompra> {
        public Conversor() { super(TipoComprobanteCompra.class); }
    }
}
