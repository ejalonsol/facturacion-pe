package pe.facturacion.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Línea del kardex: una entrada o salida con el saldo que dejó. Los saldos (y el costo de las salidas) los
 * recalcula {@link Kardex} cuando entra un movimiento con fecha anterior o se anula uno.
 */
@Entity
@Table(name = "movimiento_inventario")
public class Movimiento extends EntidadDeEmpresa {

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "almacen_id", nullable = false)
    private Long almacenId;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, columnDefinition = "char(2)")
    private OperacionInventario operacion;

    @Column(nullable = false, columnDefinition = "char(1)")
    private Sentido sentido;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 18, scale = 6)
    private BigDecimal costoUnitario;

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal valor;

    @Column(name = "saldo_cantidad", nullable = false, precision = 14, scale = 4)
    private BigDecimal saldoCantidad = BigDecimal.ZERO;

    @Column(name = "saldo_costo_promedio", nullable = false, precision = 18, scale = 6)
    private BigDecimal saldoCostoPromedio = BigDecimal.ZERO;

    @Column(name = "saldo_valor", nullable = false, precision = 20, scale = 6)
    private BigDecimal saldoValor = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 14)
    private OrigenMovimiento origen;

    @Column(name = "origen_id", nullable = false)
    private Long origenId;

    @Column(nullable = false, length = 60)
    private String referencia;

    @Column(name = "contraparte_id")
    private Long contraparteId;

    @Column(nullable = false)
    private boolean anulado;

    protected Movimiento() {}

    /** Entrada con costo conocido (compra, ajuste) o pendiente de calcular (transferencia: null). */
    public static Movimiento entrada(Long productoId, Long almacenId, LocalDate fecha, OperacionInventario op,
                                     BigDecimal cantidad, BigDecimal costoUnitario, OrigenMovimiento origen,
                                     Long origenId, String referencia) {
        Movimiento m = nuevo(productoId, almacenId, fecha, op, Sentido.ENTRADA, cantidad, origen, origenId, referencia);
        if (costoUnitario != null && costoUnitario.signum() < 0) throw new ReglaNegocioException("El costo no puede ser negativo");
        m.costoUnitario = costoUnitario == null ? BigDecimal.ZERO : costoUnitario;
        m.valor = Saldo.valorDe(cantidad, m.costoUnitario);
        return m;
    }

    /** Salida: su costo es el promedio vigente, que pone {@link Kardex}. */
    public static Movimiento salida(Long productoId, Long almacenId, LocalDate fecha, OperacionInventario op,
                                    BigDecimal cantidad, OrigenMovimiento origen, Long origenId, String referencia) {
        Movimiento m = nuevo(productoId, almacenId, fecha, op, Sentido.SALIDA, cantidad, origen, origenId, referencia);
        m.costoUnitario = BigDecimal.ZERO;
        m.valor = BigDecimal.ZERO;
        return m;
    }

    private static Movimiento nuevo(Long productoId, Long almacenId, LocalDate fecha, OperacionInventario op,
                                    Sentido sentido, BigDecimal cantidad, OrigenMovimiento origen, Long origenId,
                                    String referencia) {
        if (productoId == null || almacenId == null || fecha == null || op == null || origen == null || origenId == null) {
            throw new IllegalArgumentException("Movimiento incompleto");
        }
        if (!op.admite(sentido)) {
            throw new ReglaNegocioException("La operación «" + op.descripcion() + "» no admite " + sentido.name().toLowerCase());
        }
        if (cantidad == null || cantidad.signum() <= 0) throw new ReglaNegocioException("La cantidad debe ser mayor que cero");
        Movimiento m = new Movimiento();
        m.productoId = productoId;
        m.almacenId = almacenId;
        m.fecha = fecha;
        m.operacion = op;
        m.sentido = sentido;
        m.cantidad = cantidad;
        m.origen = origen;
        m.origenId = origenId;
        m.referencia = referencia;
        return m;
    }

    /** Aplica el movimiento al saldo anterior y guarda el resultado. Devuelve el saldo nuevo. */
    Saldo aplicar(Saldo anterior) {
        Saldo nuevo;
        if (sentido == Sentido.ENTRADA) {
            nuevo = anterior.entrada(cantidad, costoUnitario);
        } else {
            nuevo = anterior.salida(cantidad, fecha);
            costoUnitario = anterior.costoPromedio();
            valor = anterior.valor().subtract(nuevo.valor());
        }
        saldoCantidad = nuevo.cantidad();
        saldoCostoPromedio = nuevo.costoPromedio();
        saldoValor = nuevo.valor();
        return nuevo;
    }

    /** La entrada de una transferencia toma el costo con que salió del otro almacén. */
    public void costoDeTransferencia(BigDecimal costo) {
        if (sentido != Sentido.ENTRADA || operacion != OperacionInventario.TRANSFERENCIA) {
            throw new IllegalStateException("Solo la entrada de una transferencia toma el costo de su salida");
        }
        costoUnitario = costo;
        valor = Saldo.valorDe(cantidad, costo);
    }

    public void enlazar(Long contraparteId) { this.contraparteId = contraparteId; }

    public void anular() { anulado = true; }

    public Saldo saldo() { return new Saldo(saldoCantidad, saldoCostoPromedio, saldoValor); }

    public Long getProductoId() { return productoId; }
    public Long getAlmacenId() { return almacenId; }
    public LocalDate getFecha() { return fecha; }
    public OperacionInventario getOperacion() { return operacion; }
    public Sentido getSentido() { return sentido; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public BigDecimal getValor() { return valor; }
    public OrigenMovimiento getOrigen() { return origen; }
    public Long getOrigenId() { return origenId; }
    public String getReferencia() { return referencia; }
    public Long getContraparteId() { return contraparteId; }
    public boolean isAnulado() { return anulado; }
}
