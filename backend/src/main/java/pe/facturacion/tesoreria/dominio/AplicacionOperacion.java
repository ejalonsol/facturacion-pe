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

/** Lo que un cobro o un pago aplica a una cuenta. */
@Entity
@Table(name = "operacion_aplicacion")
public class AplicacionOperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operacion_id")
    private OperacionTesoreria operacion;

    @Column(nullable = false)
    private int numero;

    @Column(name = "cuenta_id", nullable = false)
    private Long cuentaId;

    @Column(nullable = false, length = 20)
    private String referencia;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    protected AplicacionOperacion() {}

    AplicacionOperacion(OperacionTesoreria operacion, int numero, Long cuentaId, String referencia, BigDecimal monto) {
        this.operacion = operacion;
        this.numero = numero;
        this.cuentaId = cuentaId;
        this.referencia = referencia;
        this.monto = monto;
    }

    public int getNumero() { return numero; }
    public Long getCuentaId() { return cuentaId; }
    public String getReferencia() { return referencia; }
    public BigDecimal getMonto() { return monto; }
}
