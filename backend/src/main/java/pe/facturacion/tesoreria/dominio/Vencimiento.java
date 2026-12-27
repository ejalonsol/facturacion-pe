package pe.facturacion.tesoreria.dominio;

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

/** Parte de una cuenta que vence en una fecha: la única al contado, una por cuota al crédito. */
@Entity
@Table(name = "cuenta_vencimiento")
public class Vencimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    protected Vencimiento() {}

    Vencimiento(Cuenta cuenta, int numero, LocalDate fecha, BigDecimal monto) {
        this.cuenta = cuenta;
        this.numero = numero;
        this.fecha = fecha;
        this.monto = monto;
    }

    public int getNumero() { return numero; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getMonto() { return monto; }
}
