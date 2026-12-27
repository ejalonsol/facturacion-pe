package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Línea de un comprobante. Se crea con él y no cambia. */
@Entity
@Table(name = "comprobante_venta_linea")
public class LineaVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comprobante_id")
    private ComprobanteVenta comprobante;

    @Column(nullable = false)
    private int numero;

    @Column(name = "linea_origen")
    private Integer lineaOrigen;

    @Embedded
    private DetalleLinea detalle;

    protected LineaVenta() {}

    LineaVenta(ComprobanteVenta comprobante, int numero, Integer lineaOrigen, DetalleLinea detalle) {
        this.comprobante = comprobante;
        this.numero = numero;
        this.lineaOrigen = lineaOrigen;
        this.detalle = detalle;
    }

    public int getNumero() { return numero; }
    public Integer getLineaOrigen() { return lineaOrigen; }
    public DetalleLinea getDetalle() { return detalle; }
}
