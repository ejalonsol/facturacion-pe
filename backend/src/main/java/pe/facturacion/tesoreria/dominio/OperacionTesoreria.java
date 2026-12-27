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
import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Un cobro a un cliente o un pago a un proveedor: una fecha, un medio (catálogo 59) y su número de operación,
 * aplicado a una o varias cuentas del mismo tercero y en la misma moneda. Cada aplicación puede ser parcial.
 * No se edita: se anula, y el monto vuelve a quedar pendiente en cada cuenta.
 */
@Entity
@Table(name = "operacion_tesoreria")
public class OperacionTesoreria extends EntidadDeEmpresa {

    public static final int MAX_APLICACIONES = 50;

    /** Lo que se aplica a una cuenta, ya bloqueada para actualizarla. */
    public record Aplicar(Cuenta cuenta, BigDecimal monto) {}

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private TipoOperacion tipo;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "tercero_documento", length = 20)
    private String terceroDocumento;

    @Column(name = "tercero_nombre", nullable = false, length = 200)
    private String terceroNombre;

    @Column(nullable = false, columnDefinition = "char(3)")
    private Moneda moneda;

    @Column(nullable = false, columnDefinition = "char(3)")
    private MedioPago medio;

    @Column(name = "numero_operacion", length = 40)
    private String numeroOperacion;

    @Column(length = 300)
    private String observacion;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    @Column(nullable = false)
    private boolean inmediata;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoOperacion estado;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @OneToMany(mappedBy = "operacion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    @BatchSize(size = 50)
    private List<AplicacionOperacion> aplicaciones = new ArrayList<>();

    protected OperacionTesoreria() {}

    /**
     * Valida y arma la operación. Las cuentas se abonan con {@link #aplicar}, cuando ya tiene id.
     *
     * @param inmediata registrada junto con su comprobante, al contado
     */
    public static OperacionTesoreria registrar(TipoOperacion tipo, LocalDate fecha, PagoInmediato medio,
                                               String observacion, List<Aplicar> aplicar, boolean inmediata) {
        if (tipo == null) throw new ReglaNegocioException("Indica si es un cobro o un pago");
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha del " + tipo.nombre());
        if (medio == null) throw new ReglaNegocioException("Indica el medio de pago");
        if (aplicar == null || aplicar.isEmpty()) throw new ReglaNegocioException("Elige al menos un comprobante");
        if (aplicar.size() > MAX_APLICACIONES) {
            throw new ReglaNegocioException("Un " + tipo.nombre() + " se aplica como máximo a " + MAX_APLICACIONES + " comprobantes");
        }
        Cuenta primera = aplicar.get(0).cuenta();
        Set<Long> vistas = new HashSet<>();
        for (Aplicar a : aplicar) {
            Cuenta c = a.cuenta();
            if (!vistas.add(c.getId())) throw new ReglaNegocioException(c.getReferencia() + " está repetido");
            if (c.getMoneda() != primera.getMoneda()) {
                throw new ReglaNegocioException("Todos los comprobantes de un " + tipo.nombre() + " son de la misma moneda");
            }
            if (c != primera && !c.tercero().mismoQue(primera.tercero())) {
                throw new ReglaNegocioException("Todos los comprobantes de un " + tipo.nombre() + " son del mismo "
                        + (tipo == TipoOperacion.COBRO ? "cliente" : "proveedor"));
            }
        }
        OperacionTesoreria o = new OperacionTesoreria();
        o.tipo = tipo;
        o.fecha = fecha;
        o.terceroDocumento = primera.getTerceroDocumento();
        o.terceroNombre = primera.getTerceroNombre();
        o.moneda = primera.getMoneda();
        o.medio = medio.medio();
        o.numeroOperacion = medio.numeroOperacion();
        o.observacion = Textos.limpio(observacion);
        if (o.observacion != null && o.observacion.length() > 300) {
            throw new ReglaNegocioException("La observación tiene como máximo 300 caracteres");
        }
        o.inmediata = inmediata;
        o.estado = EstadoOperacion.VIGENTE;
        o.total = BigDecimal.ZERO;
        int n = 0;
        for (Aplicar a : aplicar) {
            if (a.monto() == null || a.monto().signum() <= 0) {
                throw new ReglaNegocioException("El monto aplicado a " + a.cuenta().getReferencia() + " es mayor que cero");
            }
            o.aplicaciones.add(new AplicacionOperacion(o, ++n, a.cuenta().getId(), a.cuenta().getReferencia(), a.monto()));
            o.total = o.total.add(a.monto());
        }
        return o;
    }

    /** Abona cada cuenta; ahí se comprueban el saldo, el tipo de cuenta y la fecha. */
    public void aplicar(List<Aplicar> aplicar) {
        if (getId() == null) throw new IllegalStateException("Guarda la operación antes de aplicarla");
        for (Aplicar a : aplicar) a.cuenta().aplicar(tipo, getId(), fecha, a.monto());
    }

    /** Las cuentas a las que se aplicó deben devolver su abono con {@code Cuenta.retirar}. */
    public void anular(String motivo) {
        if (estado == EstadoOperacion.ANULADA) throw new ReglaNegocioException("El " + tipo.nombre() + " ya está anulado");
        String m = Textos.obligatorio(motivo, "Indica el motivo de la anulación");
        if (m.length() > 300) throw new ReglaNegocioException("El motivo tiene como máximo 300 caracteres");
        estado = EstadoOperacion.ANULADA;
        motivoAnulacion = m;
    }

    public TipoOperacion getTipo() { return tipo; }
    public LocalDate getFecha() { return fecha; }
    public String getTerceroDocumento() { return terceroDocumento; }
    public String getTerceroNombre() { return terceroNombre; }
    public Moneda getMoneda() { return moneda; }
    public MedioPago getMedio() { return medio; }
    public String getNumeroOperacion() { return numeroOperacion; }
    public String getObservacion() { return observacion; }
    public BigDecimal getTotal() { return total; }
    public boolean isInmediata() { return inmediata; }
    public EstadoOperacion getEstado() { return estado; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public List<AplicacionOperacion> getAplicaciones() { return List.copyOf(aplicaciones); }
}
