package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuota de una venta al crédito. */
@Entity
@Table(name = "comprobante_venta_cuota")
public class Cuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comprobante_id")
    private ComprobanteVenta comprobante;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    protected Cuota() {}

    Cuota(ComprobanteVenta comprobante, int numero, BigDecimal monto, LocalDate fechaVencimiento) {
        this.comprobante = comprobante;
        this.numero = numero;
        this.monto = monto;
        this.fechaVencimiento = fechaVencimiento;
    }

    public int getNumero() { return numero; }
    public BigDecimal getMonto() { return monto; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
}
