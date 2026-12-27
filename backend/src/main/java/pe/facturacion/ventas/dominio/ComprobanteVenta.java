package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.FormaPago;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Factura, boleta o nota emitida. Se crea ya emitida, con su número, y no se edita: se corrige con una
 * nota de crédito o de débito, o se anula internamente (hasta la fase 7, con motivo y auditoría).
 * Los importes salen de {@link DetalleLinea} y los totales de {@link Totales}.
 */
@Entity
@Table(name = "comprobante_venta")
public class ComprobanteVenta extends EntidadDeEmpresa {

    public static final int MAX_LINEAS = 200;
    public static final int MAX_CUOTAS = 36;
    /** Una boleta de más de este importe (en soles) exige el documento de identidad del cliente. */
    public static final BigDecimal UMBRAL_BOLETA_SIN_DOCUMENTO = new BigDecimal("700");

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Column(name = "tipo_comprobante", nullable = false, columnDefinition = "char(2)")
    private TipoComprobante tipo;

    @Column(nullable = false, columnDefinition = "char(4)")
    private String serie;

    @Column(nullable = false)
    private int numero;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoComprobante estado;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Embedded
    private ClienteComprobante cliente;

    @Column(nullable = false, columnDefinition = "char(3)")
    private Moneda moneda;

    @Column(name = "tipo_cambio", nullable = false, precision = 10, scale = 3)
    private BigDecimal tipoCambio;

    @Column(name = "almacen_id")
    private Long almacenId;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pago", nullable = false, length = 8)
    private FormaPago formaPago;

    @Embedded
    private Totales totales;

    @Embedded
    private Detraccion detraccion;

    /** Lo que el cliente paga a la empresa: el total menos la detracción. */
    @Column(name = "monto_neto", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoNeto;

    @Column(name = "referencia_id")
    private Long referenciaId;

    @Column(name = "motivo_credito", columnDefinition = "char(2)")
    private MotivoNotaCredito motivoCredito;

    @Column(name = "motivo_debito", columnDefinition = "char(2)")
    private MotivoNotaDebito motivoDebito;

    @Column(length = 250)
    private String sustento;

    @Column(name = "cotizacion_id")
    private Long cotizacionId;

    @Column(length = 300)
    private String observacion;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @Column(name = "anulado_en")
    private LocalDateTime anuladoEn;

    @Column(name = "anulado_por")
    private Long anuladoPor;

    @OneToMany(mappedBy = "comprobante", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<LineaVenta> lineas = new ArrayList<>();

    @OneToMany(mappedBy = "comprobante", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<Cuota> cuotas = new ArrayList<>();

    protected ComprobanteVenta() {}

    // --- Factura y boleta -----------------------------------------------------------------

    /** @param cuentaDetracciones cuenta del Banco de la Nación de la empresa, por si la operación está sujeta */
    public static ComprobanteVenta emitir(CabeceraVenta c, List<LineaNueva> lineas, List<CuotaNueva> cuotas,
                                          String cuentaDetracciones) {
        if (c.tipo() != TipoComprobante.FACTURA && c.tipo() != TipoComprobante.BOLETA) {
            throw new ReglaNegocioException("Aquí se emiten facturas y boletas; las notas se emiten desde el comprobante que modifican");
        }
        ComprobanteVenta v = nuevo(c.tipo(), c.serie(), c.numero(), c.fechaEmision(), c.cliente(), c.moneda(),
                c.tipoCambio(), c.almacenId(), c.observacion());
        v.cotizacionId = c.cotizacionId();
        if (lineas == null || lineas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        int n = 0;
        for (LineaNueva l : lineas) {
            n++;
            v.agregar(null, DetalleLinea.de(n, l.concepto(), l.cantidad(), l.precioUnitario()));
        }
        v.cerrarTotales();
        BigDecimal totalSoles = v.enSoles(v.totales.getTotal());
        if (v.tipo == TipoComprobante.FACTURA && !v.cliente.tieneRuc()) {
            throw new ReglaNegocioException("La factura exige un cliente con RUC; para un DNI emite una boleta");
        }
        if (v.tipo == TipoComprobante.BOLETA && !v.cliente.tieneDocumento()
                && totalSoles.compareTo(UMBRAL_BOLETA_SIN_DOCUMENTO) > 0) {
            throw new ReglaNegocioException("Una boleta de más de S/ 700 exige el documento de identidad del cliente");
        }
        if (v.almacenId == null && v.lineas.stream().anyMatch(l -> l.getDetalle().isControlaStock())) {
            throw new ReglaNegocioException("Elige el almacén del que sale la mercadería");
        }
        v.detraccion = Detraccion.calcular(v.tipo, v.detalles(), totalSoles, cuentaDetracciones);
        v.montoNeto = v.detraccion == null ? v.totales.getTotal()
                : v.totales.getTotal().subtract(v.detraccion.getMonto().divide(v.tipoCambio, 2, RoundingMode.HALF_UP));
        v.pago(c.formaPago(), cuotas);
        return v;
    }

    private void pago(FormaPago forma, List<CuotaNueva> nuevas) {
        formaPago = forma == null ? FormaPago.CONTADO : forma;
        List<CuotaNueva> lista = nuevas == null ? List.of() : nuevas;
        if (formaPago == FormaPago.CONTADO) {
            if (!lista.isEmpty()) throw new ReglaNegocioException("Una venta al contado no lleva cuotas");
            return;
        }
        if (lista.isEmpty()) throw new ReglaNegocioException("Una venta al crédito lleva al menos una cuota");
        if (lista.size() > MAX_CUOTAS) throw new ReglaNegocioException("Como máximo " + MAX_CUOTAS + " cuotas");
        BigDecimal suma = BigDecimal.ZERO;
        LocalDate anterior = fechaEmision;
        int n = 0;
        for (CuotaNueva c : lista) {
            n++;
            if (c.monto() == null || c.monto().signum() <= 0) throw new ReglaNegocioException("Cuota " + n + ": el monto debe ser mayor que cero");
            if (c.monto().stripTrailingZeros().scale() > 2) throw new ReglaNegocioException("Cuota " + n + ": el monto tiene como máximo 2 decimales");
            if (c.fechaVencimiento() == null || !c.fechaVencimiento().isAfter(anterior)) {
                throw new ReglaNegocioException("Cuota " + n + ": vence después de la emisión y de la cuota anterior");
            }
            anterior = c.fechaVencimiento();
            suma = suma.add(c.monto());
            cuotas.add(new Cuota(this, n, c.monto().setScale(2, RoundingMode.UNNECESSARY), c.fechaVencimiento()));
        }
        if (suma.compareTo(montoNeto) != 0) {
            throw new ReglaNegocioException("Las cuotas suman " + suma.setScale(2, RoundingMode.HALF_UP) + " y deben sumar "
                    + montoNeto + (detraccion == null ? "" : " (el total menos la detracción)"));
        }
    }

    // --- Notas ----------------------------------------------------------------------------

    /**
     * Nota de crédito sobre este comprobante. Según el alcance del motivo copia el comprobante entero,
     * devuelve cantidades de sus líneas a su precio, o rebaja importes; nunca pasa de lo que queda por acreditar.
     */
    public static ComprobanteVenta notaCredito(ComprobanteVenta origen, SaldoNotas saldo, MotivoNotaCredito motivo,
                                               String sustento, String serie, int numero, LocalDate fecha,
                                               List<LineaNueva> pedidas) {
        if (motivo == null) throw new ReglaNegocioException("Indica el motivo de la nota de crédito");
        ComprobanteVenta n = origen.nota(TipoComprobante.NOTA_CREDITO, serie, numero, fecha, sustento);
        n.motivoCredito = motivo;
        switch (motivo.alcance()) {
            case TOTAL -> {
                if (saldo.acreditado().signum() > 0) {
                    throw new ReglaNegocioException("Ya hay notas de crédito sobre " + origen.referencia()
                            + ": por lo que queda emite una devolución o un descuento");
                }
                int i = 0;
                for (LineaVenta l : origen.lineas) {
                    DetalleLinea d = l.getDetalle();
                    n.agregar(l.getNumero(), DetalleLinea.de(++i, d.concepto(), d.getCantidad(), d.getPrecioUnitario()));
                }
            }
            case ITEM -> {
                Set<Integer> usadas = new HashSet<>();
                int i = 0;
                for (LineaNueva p : n.exigirLineas(pedidas)) {
                    i++;
                    LineaVenta o = origen.lineaOrigen(i, p.lineaOrigen());
                    if (!usadas.add(o.getNumero())) throw new ReglaNegocioException("Línea " + i + ": esa línea ya está en la nota");
                    DetalleLinea d = o.getDetalle();
                    BigDecimal queda = d.getCantidad().subtract(saldo.devuelto(o.getNumero()));
                    if (p.cantidad() != null && p.cantidad().compareTo(queda) > 0) {
                        throw new ReglaNegocioException("Línea " + i + ": de «" + d.getDescripcion() + "» quedan "
                                + queda.stripTrailingZeros().toPlainString() + " por devolver");
                    }
                    n.agregar(o.getNumero(), DetalleLinea.de(i, d.concepto(), p.cantidad(), d.getPrecioUnitario()));
                }
            }
            case IMPORTE -> n.lineasDeImporte(origen, pedidas);
        }
        n.cerrarTotales();
        BigDecimal queda = origen.totales.getTotal().subtract(saldo.acreditado());
        if (n.totales.getTotal().compareTo(queda) > 0) {
            throw new ReglaNegocioException("La nota suma " + n.totales.getTotal() + " y a " + origen.referencia()
                    + " le quedan " + queda + " por acreditar");
        }
        return n;
    }

    /** Nota de débito: suma intereses, penalidades o un mayor valor. No mueve stock. */
    public static ComprobanteVenta notaDebito(ComprobanteVenta origen, MotivoNotaDebito motivo, String sustento,
                                              String serie, int numero, LocalDate fecha, List<LineaNueva> pedidas) {
        if (motivo == null) throw new ReglaNegocioException("Indica el motivo de la nota de débito");
        ComprobanteVenta n = origen.nota(TipoComprobante.NOTA_DEBITO, serie, numero, fecha, sustento);
        n.motivoDebito = motivo;
        n.lineasDeImporte(origen, pedidas);
        n.cerrarTotales();
        return n;
    }

    private ComprobanteVenta nota(TipoComprobante tipoNota, String serieNota, int numeroNota, LocalDate fecha,
                                  String sustentoNota) {
        if (estado != EstadoComprobante.EMITIDO) throw new ReglaNegocioException(referencia() + " está anulado");
        if (esNota()) throw new ReglaNegocioException("Una nota modifica una factura o una boleta, no otra nota");
        String s = serieNota == null ? "" : serieNota.trim();
        if (s.isEmpty() || s.charAt(0) != serie.charAt(0)) {
            throw new ReglaNegocioException("La serie de la nota empieza por " + serie.charAt(0) + ", como "
                    + (tipo == TipoComprobante.FACTURA ? "la factura" : "la boleta") + " que modifica");
        }
        if (fecha != null && fecha.isBefore(fechaEmision)) {
            throw new ReglaNegocioException("La nota no puede ser anterior al comprobante (" + fechaEmision.format(DIA) + ")");
        }
        String motivoTexto = Textos.obligatorio(sustentoNota, "Explica el sustento de la nota");
        if (motivoTexto.length() > 250) throw new ReglaNegocioException("El sustento tiene como máximo 250 caracteres");
        ComprobanteVenta n = nuevo(tipoNota, s, numeroNota, fecha, cliente, moneda, tipoCambio, almacenId, null);
        n.referenciaId = getId();
        n.sustento = motivoTexto;
        n.formaPago = FormaPago.CONTADO;
        return n;
    }

    /** Líneas de una nota por importe: sobre una línea del comprobante o un concepto libre de una afectación que tenga. */
    private void lineasDeImporte(ComprobanteVenta origen, List<LineaNueva> pedidas) {
        int i = 0;
        for (LineaNueva p : exigirLineas(pedidas)) {
            i++;
            if (p.lineaOrigen() != null) {
                LineaVenta o = origen.lineaOrigen(i, p.lineaOrigen());
                agregar(o.getNumero(), DetalleLinea.de(i, o.getDetalle().concepto(), p.cantidad(), p.precioUnitario()));
                continue;
            }
            AfectacionIgv a = p.concepto() == null ? null : p.concepto().afectacion();
            if (a != null && origen.lineas.stream().noneMatch(l -> l.getDetalle().getAfectacion() == a)) {
                throw new ReglaNegocioException("Línea " + i + ": " + origen.referencia() + " no tiene operaciones "
                        + a.descripcion().toLowerCase());
            }
            Concepto c = p.concepto() == null ? Concepto.libre(null, null) : Concepto.libre(p.concepto().descripcion(), a);
            agregar(null, DetalleLinea.de(i, c, p.cantidad(), p.precioUnitario()));
        }
    }

    private List<LineaNueva> exigirLineas(List<LineaNueva> pedidas) {
        if (pedidas == null || pedidas.isEmpty()) throw new ReglaNegocioException("Agrega al menos una línea a la nota");
        return pedidas;
    }

    private LineaVenta lineaOrigen(int i, Integer numeroLinea) {
        if (numeroLinea == null) throw new ReglaNegocioException("Línea " + i + ": elige la línea del comprobante");
        return lineas.stream().filter(l -> l.getNumero() == numeroLinea).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("Línea " + i + ": " + referencia() + " no tiene la línea " + numeroLinea));
    }

    // --- Comunes -------------------------------------------------------------------------

    private static ComprobanteVenta nuevo(TipoComprobante tipo, String serie, int numero, LocalDate fecha,
                                          ClienteComprobante cliente, Moneda moneda, BigDecimal tipoCambio,
                                          Long almacenId, String observacion) {
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha de emisión");
        if (cliente == null) throw new ReglaNegocioException("Indica el cliente");
        if (moneda == null) throw new ReglaNegocioException("Indica la moneda");
        if (tipoCambio == null || tipoCambio.signum() <= 0) throw new ReglaNegocioException("El tipo de cambio debe ser mayor que cero");
        String obs = Textos.limpio(observacion);
        if (obs != null && obs.length() > 300) throw new ReglaNegocioException("La observación tiene como máximo 300 caracteres");
        ComprobanteVenta v = new ComprobanteVenta();
        v.tipo = tipo;
        v.serie = serie;
        v.numero = numero;
        v.estado = EstadoComprobante.EMITIDO;
        v.fechaEmision = fecha;
        v.cliente = cliente;
        v.moneda = moneda;
        v.tipoCambio = tipoCambio;
        v.almacenId = almacenId;
        v.observacion = obs;
        v.formaPago = FormaPago.CONTADO;
        return v;
    }

    private void agregar(Integer lineaOrigen, DetalleLinea d) {
        if (lineas.size() >= MAX_LINEAS) throw new ReglaNegocioException("Un comprobante tiene como máximo " + MAX_LINEAS + " líneas");
        lineas.add(new LineaVenta(this, lineas.size() + 1, lineaOrigen, d));
    }

    private void cerrarTotales() {
        totales = Totales.de(detalles());
        montoNeto = totales.getTotal();
    }

    private List<DetalleLinea> detalles() {
        return lineas.stream().map(LineaVenta::getDetalle).toList();
    }

    private BigDecimal enSoles(BigDecimal monto) {
        return monto.multiply(tipoCambio).setScale(2, RoundingMode.HALF_UP);
    }

    /** Anulación interna (antes de la fase 7). Quien llama comprueba que no tenga notas vigentes. */
    public void anular(String motivo, Long usuarioId, LocalDateTime ahora) {
        if (estado == EstadoComprobante.ANULADO) throw new ConflictoException(referencia() + " ya está anulado");
        String m = Textos.obligatorio(motivo, "Indica el motivo de la anulación");
        if (m.length() > 300) throw new ReglaNegocioException("El motivo tiene como máximo 300 caracteres");
        motivoAnulacion = m;
        anuladoEn = ahora;
        anuladoPor = usuarioId;
        estado = EstadoComprobante.ANULADO;
    }

    public boolean esNota() {
        return tipo == TipoComprobante.NOTA_CREDITO || tipo == TipoComprobante.NOTA_DEBITO;
    }

    public String referencia() {
        return serie + "-" + String.format("%08d", numero);
    }

    /** Lo que sale del almacén: las líneas de productos que controlan stock. */
    /**
     * Lo que tesorería registra como cuenta por cobrar (factura, boleta o nota de débito).
     *
     * @param cobro si se cobró al emitirlo (solo al contado); null si queda pendiente
     */
    public VentaPorCobrar eventoPorCobrar(PagoInmediato cobro) {
        if (tipo == TipoComprobante.NOTA_CREDITO) throw new IllegalStateException("Una nota de crédito no se cobra");
        if (cobro != null && formaPago == FormaPago.CREDITO) {
            throw new ReglaNegocioException("Una venta al crédito no se cobra al emitirla: registra los cobros de sus cuotas");
        }
        List<VentaPorCobrar.Vencimiento> vencen = formaPago == FormaPago.CREDITO
                ? cuotas.stream().map(q -> new VentaPorCobrar.Vencimiento(q.getFechaVencimiento(), q.getMonto())).toList()
                : List.of(new VentaPorCobrar.Vencimiento(fechaEmision, montoNeto));
        return new VentaPorCobrar(getId(), tipo.codigo(), referencia(), cliente.getClienteId(), cliente.getTipoDocumento(),
                cliente.getDocumento(), cliente.getNombre(), moneda, fechaEmision, montoNeto, vencen, cobro);
    }

    /** Lo que una nota de crédito descuenta de la deuda del comprobante que modifica. */
    public CreditoAplicado eventoCredito() {
        if (tipo != TipoComprobante.NOTA_CREDITO) throw new IllegalStateException("Solo una nota de crédito");
        return new CreditoAplicado(getId(), referenciaId, fechaEmision, totales.getTotal());
    }

    public ComprobanteEmitido eventoEmision() {
        return new ComprobanteEmitido(getId(), almacenId, fechaEmision, tipo.codigo() + " " + referencia(),
                lineas.stream().map(LineaVenta::getDetalle).filter(DetalleLinea::isControlaStock)
                        .map(d -> new ComprobanteEmitido.Producto(d.getProductoId(), d.getCantidad())).toList());
    }

    /** Lo que vuelve al almacén, si el motivo devuelve mercadería. */
    public NotaCreditoEmitida eventoDevolucion() {
        List<ComprobanteEmitido.Producto> vuelven = motivoCredito != null && motivoCredito.devuelveStock()
                ? lineas.stream().map(LineaVenta::getDetalle).filter(DetalleLinea::isControlaStock)
                        .map(d -> new ComprobanteEmitido.Producto(d.getProductoId(), d.getCantidad())).toList()
                : List.of();
        return new NotaCreditoEmitida(getId(), referenciaId, almacenId, fechaEmision, tipo.codigo() + " " + referencia(), vuelven);
    }

    public TipoComprobante getTipo() { return tipo; }
    public String getSerie() { return serie; }
    public int getNumero() { return numero; }
    public EstadoComprobante getEstado() { return estado; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public ClienteComprobante getCliente() { return cliente; }
    public Moneda getMoneda() { return moneda; }
    public BigDecimal getTipoCambio() { return tipoCambio; }
    public Long getAlmacenId() { return almacenId; }
    public FormaPago getFormaPago() { return formaPago; }
    public Totales getTotales() { return totales; }
    public Detraccion getDetraccion() { return detraccion; }
    public BigDecimal getMontoNeto() { return montoNeto; }
    public Long getReferenciaId() { return referenciaId; }
    public MotivoNotaCredito getMotivoCredito() { return motivoCredito; }
    public MotivoNotaDebito getMotivoDebito() { return motivoDebito; }
    public String getSustento() { return sustento; }
    public Long getCotizacionId() { return cotizacionId; }
    public String getObservacion() { return observacion; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public LocalDateTime getAnuladoEn() { return anuladoEn; }
    public Long getAnuladoPor() { return anuladoPor; }
    public List<LineaVenta> getLineas() { return List.copyOf(lineas); }
    public List<Cuota> getCuotas() { return List.copyOf(cuotas); }
}
