package pe.facturacion.tesoreria.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Lo que redujo una cuenta: un cobro, un pago o una nota de crédito vigentes ({@code origenId} es su id). */
@Entity
@Table(name = "cuenta_abono")
public class Abono {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TipoAbono tipo;

    @Column(name = "origen_id", nullable = false)
    private Long origenId;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    protected Abono() {}

    Abono(Cuenta cuenta, TipoAbono tipo, Long origenId, LocalDate fecha, BigDecimal monto) {
        this.cuenta = cuenta;
        this.tipo = tipo;
        this.origenId = origenId;
        this.fecha = fecha;
        this.monto = monto;
    }

    boolean es(TipoAbono t, Long origen) {
        return tipo == t && origenId.equals(origen);
    }

    public TipoAbono getTipo() { return tipo; }
    public Long getOrigenId() { return origenId; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getMonto() { return monto; }
}
