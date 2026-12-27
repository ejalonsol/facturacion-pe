package pe.facturacion.tesoreria.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lo que se debe por un comprobante: por cobrar (factura, boleta o nota de débito) o por pagar (compra).
 * La reducen los cobros o pagos y, en una venta, las notas de crédito; anularlos devuelve el saldo.
 * <ul>
 *   <li>Un cobro o un pago no pasa del saldo pendiente.</li>
 *   <li>Una nota de crédito puede pasarlo: la cuenta queda con saldo a favor del cliente (negativo).</li>
 *   <li>Los abonos cubren primero el vencimiento más antiguo; con eso se calcula la antigüedad.</li>
 * </ul>
 * Se crea en la misma transacción que el comprobante y se anula con él.
 */
@Entity
@Table(name = "cuenta")
public class Cuenta extends EntidadDeEmpresa {

    /** Lo que se muestra cuando un vencimiento está pendiente o pagado. */
    public record Pendiente(int numero, LocalDate fecha, BigDecimal monto, BigDecimal pendiente) {}

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 7)
    private TipoCuenta tipo;

    @Column(name = "origen_id", nullable = false)
    private Long origenId;

    @Column(name = "tipo_comprobante", nullable = false, columnDefinition = "char(2)")
    private String tipoComprobante;

    @Column(nullable = false, length = 20)
    private String referencia;

    @Column(name = "tercero_id")
    private Long terceroId;

    @Column(name = "tercero_tipo_documento", columnDefinition = "char(1)")
    private TipoDocumento terceroTipoDocumento;

    @Column(name = "tercero_documento", length = 20)
    private String terceroDocumento;

    @Column(name = "tercero_nombre", nullable = false, length = 200)
    private String terceroNombre;

    @Column(nullable = false, columnDefinition = "char(3)")
    private Moneda moneda;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal importe;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal abonado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private EstadoCuenta estado;

    @OneToMany(mappedBy = "cuenta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    @BatchSize(size = 50)
    private List<Vencimiento> vencimientos = new ArrayList<>();

    @OneToMany(mappedBy = "cuenta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha, id")
    private List<Abono> abonos = new ArrayList<>();

    protected Cuenta() {}

    /**
     * @param vencen fecha y monto de cada parte; deben sumar el importe
     */
    public static Cuenta abrir(TipoCuenta tipo, Long origenId, String tipoComprobante, String referencia,
                               TerceroCuenta tercero, Moneda moneda, LocalDate fechaEmision, BigDecimal importe,
                               List<Parte> vencen) {
        if (importe == null || importe.signum() <= 0) throw new ReglaNegocioException("La cuenta no tiene importe");
        if (vencen == null || vencen.isEmpty()) throw new ReglaNegocioException("La cuenta no tiene vencimientos");
        BigDecimal suma = vencen.stream().map(Parte::monto).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (suma.compareTo(importe) != 0) {
            throw new ReglaNegocioException("Los vencimientos suman " + suma + " y la cuenta es de " + importe);
        }
        Cuenta c = new Cuenta();
        c.tipo = tipo;
        c.origenId = origenId;
        c.tipoComprobante = tipoComprobante;
        c.referencia = referencia;
        c.terceroId = tercero.id();
        c.terceroTipoDocumento = tercero.tipoDocumento();
        c.terceroDocumento = tercero.documento();
        c.terceroNombre = tercero.nombre();
        c.moneda = moneda;
        c.fechaEmision = fechaEmision;
        c.importe = importe;
        c.abonado = BigDecimal.ZERO;
        c.estado = EstadoCuenta.VIGENTE;
        int n = 0;
        for (Parte p : vencen.stream().sorted(Comparator.comparing(Parte::fecha)).toList()) {
            if (p.fecha().isBefore(fechaEmision)) throw new ReglaNegocioException("Un vencimiento es anterior a la emisión");
            c.vencimientos.add(new Vencimiento(c, ++n, p.fecha(), p.monto()));
        }
        return c;
    }

    /** Fecha y monto de una parte de la cuenta. */
    public record Parte(LocalDate fecha, BigDecimal monto) {}

    /** Un cobro o un pago: no pasa del saldo, ni es anterior a la emisión. */
    public void aplicar(TipoOperacion operacion, Long operacionId, LocalDate fecha, BigDecimal monto) {
        if (operacion.cuenta() != tipo) {
            throw new ReglaNegocioException(referencia + " es una cuenta por " + (tipo == TipoCuenta.COBRAR ? "cobrar" : "pagar")
                    + ": no admite un " + operacion.nombre());
        }
        comprobarVigente();
        if (monto == null || monto.signum() <= 0) throw new ReglaNegocioException("El monto aplicado a " + referencia + " es mayor que cero");
        if (monto.stripTrailingZeros().scale() > 2) {
            throw new ReglaNegocioException("El monto aplicado a " + referencia + " tiene como máximo 2 decimales");
        }
        if (monto.compareTo(saldo()) > 0) {
            throw new ReglaNegocioException(referencia + " tiene un saldo de " + moneda.codigo() + " " + saldo()
                    + ": no se le puede aplicar " + monto);
        }
        if (fecha.isBefore(fechaEmision)) {
            throw new ReglaNegocioException("El " + operacion.nombre() + " no puede ser anterior a la emisión de " + referencia);
        }
        abonar(operacion.abono(), operacionId, fecha, monto);
    }

    /** Una nota de crédito vigente: puede dejar saldo a favor del cliente. */
    public void acreditar(Long notaId, LocalDate fecha, BigDecimal monto) {
        if (tipo != TipoCuenta.COBRAR) throw new IllegalStateException("Solo una cuenta por cobrar recibe notas de crédito");
        comprobarVigente();
        abonar(TipoAbono.NOTA_CREDITO, notaId, fecha, monto);
    }

    private void abonar(TipoAbono t, Long origen, LocalDate fecha, BigDecimal monto) {
        if (abonos.stream().anyMatch(a -> a.es(t, origen))) throw new IllegalStateException("Abono repetido");
        abonos.add(new Abono(this, t, origen, fecha, monto));
        abonado = abonado.add(monto);
    }

    /** Se anuló el cobro, el pago o la nota de crédito: su monto vuelve a estar pendiente. */
    public void retirar(TipoAbono t, Long origen) {
        Abono a = abonos.stream().filter(x -> x.es(t, origen)).findFirst()
                .orElseThrow(() -> new IllegalStateException("La cuenta " + referencia + " no tiene ese abono"));
        abonos.remove(a);
        abonado = abonado.subtract(a.getMonto());
    }

    /** Con el comprobante. Si aún tiene cobros o pagos, se anulan primero. */
    public void anular() {
        comprobarVigente();
        if (abonos.stream().anyMatch(a -> a.getTipo() != TipoAbono.NOTA_CREDITO)) {
            String que = tipo == TipoCuenta.COBRAR ? "cobros" : "pagos";
            throw new ReglaNegocioException(referencia + " tiene " + que + " vigentes: anúlalos primero en Cobros y pagos");
        }
        estado = EstadoCuenta.ANULADA;
    }

    private void comprobarVigente() {
        if (estado != EstadoCuenta.VIGENTE) throw new ReglaNegocioException(referencia + " está anulado");
    }

    public BigDecimal saldo() {
        return importe.subtract(abonado);
    }

    public boolean pendiente() {
        return estado == EstadoCuenta.VIGENTE && saldo().signum() > 0;
    }

    /** Cada vencimiento con lo que queda de él: los abonos cubren primero el más antiguo. */
    public List<Pendiente> pendientes() {
        BigDecimal resto = abonado.max(BigDecimal.ZERO);
        List<Pendiente> r = new ArrayList<>();
        for (Vencimiento v : vencimientos) {
            BigDecimal cubierto = resto.min(v.getMonto());
            resto = resto.subtract(cubierto);
            BigDecimal falta = estado == EstadoCuenta.VIGENTE ? v.getMonto().subtract(cubierto) : BigDecimal.ZERO;
            r.add(new Pendiente(v.getNumero(), v.getFecha(), v.getMonto(), falta));
        }
        return r;
    }

    /** El primer vencimiento con algo pendiente; si está pagada, el último. */
    public LocalDate proximoVencimiento() {
        return pendientes().stream().filter(p -> p.pendiente().signum() > 0).map(Pendiente::fecha).findFirst()
                .orElse(vencimientos.get(vencimientos.size() - 1).getFecha());
    }

    public TerceroCuenta tercero() {
        return new TerceroCuenta(terceroId, terceroTipoDocumento, terceroDocumento, terceroNombre);
    }

    public TipoCuenta getTipo() { return tipo; }
    public Long getOrigenId() { return origenId; }
    public String getTipoComprobante() { return tipoComprobante; }
    public String getReferencia() { return referencia; }
    public String getTerceroDocumento() { return terceroDocumento; }
    public String getTerceroNombre() { return terceroNombre; }
    public TipoDocumento getTerceroTipoDocumento() { return terceroTipoDocumento; }
    public Moneda getMoneda() { return moneda; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public BigDecimal getImporte() { return importe; }
    public BigDecimal getAbonado() { return abonado; }
    public EstadoCuenta getEstado() { return estado; }
    public List<Vencimiento> getVencimientos() { return List.copyOf(vencimientos); }
    public List<Abono> getAbonos() { return List.copyOf(abonos); }
}
