package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.catalogo.dominio.AfectacionIgv;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * Totales de un comprobante: la suma de sus líneas ya redondeadas, nunca un cálculo sobre el total.
 * Las operaciones se separan por afectación, como pide SUNAT.
 */
@Embeddable
public class Totales {

    @Column(name = "op_gravadas", nullable = false, precision = 14, scale = 2)
    private BigDecimal opGravadas;

    @Column(name = "op_exoneradas", nullable = false, precision = 14, scale = 2)
    private BigDecimal opExoneradas;

    @Column(name = "op_inafectas", nullable = false, precision = 14, scale = 2)
    private BigDecimal opInafectas;

    @Column(name = "op_exportacion", nullable = false, precision = 14, scale = 2)
    private BigDecimal opExportacion;

    @Column(name = "total_igv", nullable = false, precision = 14, scale = 2)
    private BigDecimal igv;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    protected Totales() {}

    public static Totales de(Collection<DetalleLinea> lineas) {
        Totales t = new Totales();
        t.opGravadas = cero();
        t.opExoneradas = cero();
        t.opInafectas = cero();
        t.opExportacion = cero();
        t.igv = cero();
        t.total = cero();
        for (DetalleLinea l : lineas) {
            switch (l.getAfectacion()) {
                case GRAVADO -> t.opGravadas = t.opGravadas.add(l.getValorVenta());
                case EXONERADO -> t.opExoneradas = t.opExoneradas.add(l.getValorVenta());
                case INAFECTO -> t.opInafectas = t.opInafectas.add(l.getValorVenta());
                case EXPORTACION -> t.opExportacion = t.opExportacion.add(l.getValorVenta());
            }
            t.igv = t.igv.add(l.getIgv());
            t.total = t.total.add(l.getImporte());
        }
        return t;
    }

    private static BigDecimal cero() {
        return Redondeo.importe(BigDecimal.ZERO);
    }

    /** Valor de venta de una afectación, para el PDF. */
    public BigDecimal operaciones(AfectacionIgv a) {
        return switch (a) {
            case GRAVADO -> opGravadas;
            case EXONERADO -> opExoneradas;
            case INAFECTO -> opInafectas;
            case EXPORTACION -> opExportacion;
        };
    }

    public BigDecimal getOpGravadas() { return opGravadas; }
    public BigDecimal getOpExoneradas() { return opExoneradas; }
    public BigDecimal getOpInafectas() { return opInafectas; }
    public BigDecimal getOpExportacion() { return opExportacion; }
    public BigDecimal getIgv() { return igv; }
    public BigDecimal getTotal() { return total; }
}
