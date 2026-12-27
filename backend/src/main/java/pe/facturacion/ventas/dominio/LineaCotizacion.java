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

@Entity
@Table(name = "cotizacion_linea")
public class LineaCotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cotizacion_id")
    private Cotizacion cotizacion;

    @Column(nullable = false)
    private int numero;

    @Embedded
    private DetalleLinea detalle;

    protected LineaCotizacion() {}

    LineaCotizacion(Cotizacion cotizacion, int numero, DetalleLinea detalle) {
        this.cotizacion = cotizacion;
        this.numero = numero;
        this.detalle = detalle;
    }

    public int getNumero() { return numero; }
    public DetalleLinea getDetalle() { return detalle; }
}
