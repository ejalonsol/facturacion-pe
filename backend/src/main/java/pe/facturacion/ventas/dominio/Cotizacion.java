package pe.facturacion.ventas.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Propuesta de precios para un cliente. No mueve stock ni lleva número de serie. Al facturarla, la factura
 * o boleta parte de sus líneas y la cotización queda marcada; hace el papel de borrador.
 */
@Entity
@Table(name = "cotizacion")
public class Cotizacion extends EntidadDeEmpresa {

    public static final int MAX_DIAS_VALIDEZ = 90;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "valida_hasta", nullable = false)
    private LocalDate validaHasta;

    @Embedded
    private ClienteComprobante cliente;

    @Column(nullable = false, columnDefinition = "char(3)")
    private Moneda moneda;

    @Embedded
    private Totales totales;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoCotizacion estado;

    @Column(name = "comprobante_id")
    private Long comprobanteId;

    @Column(length = 300)
    private String observacion;

    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<LineaCotizacion> lineas = new ArrayList<>();

    protected Cotizacion() {}

    public static Cotizacion crear(LocalDate fecha, LocalDate validaHasta, ClienteComprobante cliente, Moneda moneda,
                                   String observacion, List<LineaNueva> lineas) {
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha");
        if (validaHasta == null || validaHasta.isBefore(fecha)) throw new ReglaNegocioException("La validez no puede ser anterior a la fecha");
        if (validaHasta.isAfter(fecha.plusDays(MAX_DIAS_VALIDEZ))) {
            throw new ReglaNegocioException("Una cotización vale como máximo " + MAX_DIAS_VALIDEZ + " días");
        }
        if (lineas == null || lineas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        if (lineas.size() > ComprobanteVenta.MAX_LINEAS) {
            throw new ReglaNegocioException("Una cotización tiene como máximo " + ComprobanteVenta.MAX_LINEAS + " líneas");
        }
        String obs = Textos.limpio(observacion);
        if (obs != null && obs.length() > 300) throw new ReglaNegocioException("La observación tiene como máximo 300 caracteres");
        Cotizacion c = new Cotizacion();
        c.fecha = fecha;
        c.validaHasta = validaHasta;
        c.cliente = cliente == null ? ClienteComprobante.varios(null) : cliente;
        c.moneda = moneda == null ? Moneda.SOLES : moneda;
        c.observacion = obs;
        c.estado = EstadoCotizacion.VIGENTE;
        int n = 0;
        for (LineaNueva l : lineas) {
            n++;
            if (l.concepto() == null || l.concepto().productoId() == null) {
                throw new ReglaNegocioException("Línea " + n + ": elige el producto");
            }
            c.lineas.add(new LineaCotizacion(c, n, DetalleLinea.de(n, l.concepto(), l.cantidad(), l.precioUnitario())));
        }
        c.totales = Totales.de(c.lineas.stream().map(LineaCotizacion::getDetalle).toList());
        return c;
    }

    /** VIGENTE se muestra como vencida pasada su fecha de validez. */
    public boolean vencida(LocalDate hoy) {
        return estado == EstadoCotizacion.VIGENTE && hoy.isAfter(validaHasta);
    }

    /** La factura o boleta que se emitió a partir de ella. */
    public void facturar(Long comprobante, LocalDate hoy) {
        if (estado == EstadoCotizacion.FACTURADA) throw new ConflictoException("La cotización ya se facturó");
        if (estado == EstadoCotizacion.ANULADA) throw new ReglaNegocioException("La cotización está anulada");
        if (vencida(hoy)) throw new ReglaNegocioException("La cotización venció: crea una nueva con los precios de hoy");
        comprobanteId = comprobante;
        estado = EstadoCotizacion.FACTURADA;
    }

    public void anular() {
        if (estado == EstadoCotizacion.FACTURADA) throw new ReglaNegocioException("Una cotización facturada no se anula: anula el comprobante");
        if (estado == EstadoCotizacion.ANULADA) throw new ConflictoException("La cotización ya está anulada");
        estado = EstadoCotizacion.ANULADA;
    }

    public String referencia() {
        return "COT-" + String.format("%06d", getId());
    }

    public LocalDate getFecha() { return fecha; }
    public LocalDate getValidaHasta() { return validaHasta; }
    public ClienteComprobante getCliente() { return cliente; }
    public Moneda getMoneda() { return moneda; }
    public Totales getTotales() { return totales; }
    public EstadoCotizacion getEstado() { return estado; }
    public Long getComprobanteId() { return comprobanteId; }
    public String getObservacion() { return observacion; }
    public List<LineaCotizacion> getLineas() { return List.copyOf(lineas); }
}
