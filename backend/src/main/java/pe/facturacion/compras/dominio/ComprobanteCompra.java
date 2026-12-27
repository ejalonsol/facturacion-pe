package pe.facturacion.compras.dominio;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.TipoDocumento;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.PrecioVenta;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Igv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Comprobante de un proveedor. Al registrarse calcula, por línea:
 * <ul>
 *   <li>importe = cantidad × precio con IGV, a 2 decimales;</li>
 *   <li>base e IGV: si es una factura y el producto está gravado, base = importe ÷ 1,18 y el IGV es el resto
 *       (crédito fiscal); si no, todo el importe es base;</li>
 *   <li>costo unitario en soles para el kardex = precio de compra con IGV × tipo de cambio, a 6 decimales,
 *       tal como se escribió (sin separar el IGV, también en facturas);</li>
 *   <li>precio de venta: el que escribió quien compra o el propuesto, precio de compra con IGV en soles
 *       más el margen de la empresa ({@link PrecioVenta}).</li>
 * </ul>
 * Los totales son la suma de las líneas ya redondeadas. Un comprobante registrado no se edita: se anula.
 */
@Entity
@Table(name = "comprobante_compra")
public class ComprobanteCompra extends EntidadDeEmpresa {

    public static final int MAX_LINEAS = 200;
    private static final BigDecimal UNO_MAS_IGV = BigDecimal.ONE.add(Igv.TASA);

    @Column(name = "proveedor_id", nullable = false)
    private Long proveedorId;

    @Column(name = "proveedor_documento", nullable = false, length = 20)
    private String proveedorDocumento;

    @Column(name = "proveedor_nombre", nullable = false, length = 200)
    private String proveedorNombre;

    @Column(name = "proveedor_tipo_documento", nullable = false, columnDefinition = "char(1)")
    private TipoDocumento proveedorTipoDocumento;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pago", nullable = false, length = 8)
    private FormaPago formaPago;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    @Column(name = "tipo_comprobante", nullable = false, columnDefinition = "char(2)")
    private TipoComprobanteCompra tipo;

    @Column(nullable = false, length = 4)
    private String serie;

    @Column(nullable = false)
    private int numero;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "almacen_id", nullable = false)
    private Long almacenId;

    @Column(nullable = false, columnDefinition = "char(3)")
    private Moneda moneda;

    @Column(name = "tipo_cambio", nullable = false, precision = 10, scale = 3)
    private BigDecimal tipoCambio;

    @Column(name = "total_base", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalBase;

    @Column(name = "total_igv", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalIgv;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    @Column(length = 300)
    private String observacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoCompra estado;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<LineaCompra> lineas = new ArrayList<>();

    protected ComprobanteCompra() {}

    /** @param margenVenta margen de la empresa en %, para proponer el precio de venta */
    public static ComprobanteCompra registrar(CabeceraCompra c, List<LineaNueva> lineas, BigDecimal margenVenta) {
        if (lineas == null || lineas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        if (lineas.size() > MAX_LINEAS) throw new ReglaNegocioException("Un comprobante tiene como máximo " + MAX_LINEAS + " líneas");
        ComprobanteCompra cc = new ComprobanteCompra();
        cc.proveedorId = c.proveedorId();
        cc.proveedorDocumento = c.proveedorDocumento();
        cc.proveedorNombre = c.proveedorNombre();
        cc.proveedorTipoDocumento = c.proveedorTipoDocumento();
        cc.formaPago = c.formaPago();
        cc.fechaVencimiento = c.fechaVencimiento();
        cc.tipo = c.tipo();
        cc.serie = c.serie();
        cc.numero = c.numero();
        cc.fechaEmision = c.fechaEmision();
        cc.almacenId = c.almacenId();
        cc.moneda = c.moneda();
        cc.tipoCambio = c.tipoCambio();
        cc.observacion = c.observacion();
        cc.estado = EstadoCompra.REGISTRADA;
        cc.totalBase = BigDecimal.ZERO;
        cc.totalIgv = BigDecimal.ZERO;
        cc.total = BigDecimal.ZERO;
        int n = 0;
        for (LineaNueva l : lineas) {
            n++;
            validar(l, n);
            LineaCompra.Importes i = cc.importes(l);
            BigDecimal precioVenta = l.precioVenta() != null ? l.precioVenta()
                    : PrecioVenta.desdeCompra(l.precioUnitario().multiply(cc.tipoCambio), margenVenta);
            cc.lineas.add(new LineaCompra(cc, n, l, i, precioVenta));
            cc.totalBase = cc.totalBase.add(i.base());
            cc.totalIgv = cc.totalIgv.add(i.igv());
            cc.total = cc.total.add(i.importe());
        }
        return cc;
    }

    private static void validar(LineaNueva l, int n) {
        String linea = "Línea " + n + ": ";
        if (l.productoId() == null) throw new ReglaNegocioException(linea + "elige el producto");
        if (l.cantidad() == null || l.cantidad().signum() <= 0) throw new ReglaNegocioException(linea + "la cantidad debe ser mayor que cero");
        if (l.cantidad().stripTrailingZeros().scale() > 4) throw new ReglaNegocioException(linea + "la cantidad tiene como máximo 4 decimales");
        if (l.precioUnitario() == null || l.precioUnitario().signum() < 0) {
            throw new ReglaNegocioException(linea + "el precio de compra no puede ser negativo");
        }
        if (l.precioVenta() != null && l.precioVenta().signum() < 0) {
            throw new ReglaNegocioException(linea + "el precio de venta no puede ser negativo");
        }
    }

    private LineaCompra.Importes importes(LineaNueva l) {
        BigDecimal importe = l.cantidad().multiply(l.precioUnitario()).setScale(2, RoundingMode.HALF_UP);
        boolean conCredito = tipo.daCreditoFiscal() && l.afectacion() == AfectacionIgv.GRAVADO;
        BigDecimal base = conCredito ? importe.divide(UNO_MAS_IGV, 2, RoundingMode.HALF_UP) : importe;
        BigDecimal igv = importe.subtract(base);
        BigDecimal costo = l.precioUnitario().multiply(tipoCambio).setScale(6, RoundingMode.HALF_UP);
        return new LineaCompra.Importes(importe, base, igv, costo);
    }

    public void anular(String motivo) {
        if (estado == EstadoCompra.ANULADA) throw new ConflictoException("El comprobante ya está anulado");
        motivoAnulacion = Textos.obligatorio(motivo, "Indica el motivo de la anulación");
        if (motivoAnulacion.length() > 300) throw new ReglaNegocioException("El motivo tiene como máximo 300 caracteres");
        estado = EstadoCompra.ANULADA;
    }

    public String referencia() {
        return serie + "-" + String.format("%08d", numero);
    }

    /** Lo que entra al almacén: las líneas de productos que controlan stock. */
    public CompraRegistrada evento() {
        return new CompraRegistrada(getId(), almacenId, fechaEmision, tipo.codigo() + " " + referencia(),
                lineas.stream().filter(LineaCompra::isControlaStock)
                        .map(l -> new CompraRegistrada.Entrada(l.getProductoId(), l.getCantidad(), l.getCostoUnitario()))
                        .toList());
    }

    /**
     * Lo que tesorería registra como cuenta por pagar.
     *
     * @param pago si se pagó al registrarla (solo al contado); null si queda pendiente
     */
    public CompraPorPagar eventoPorPagar(PagoInmediato pago) {
        if (pago != null && formaPago == FormaPago.CREDITO) {
            throw new ReglaNegocioException("Una compra al crédito no se paga al registrarla: registra el pago cuando lo hagas");
        }
        return new CompraPorPagar(getId(), tipo.codigo(), referencia(), proveedorId, proveedorTipoDocumento,
                proveedorDocumento, proveedorNombre, moneda, fechaEmision, fechaVencimiento, total, pago);
    }

    public Long getProveedorId() { return proveedorId; }
    public TipoDocumento getProveedorTipoDocumento() { return proveedorTipoDocumento; }
    public FormaPago getFormaPago() { return formaPago; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public String getProveedorDocumento() { return proveedorDocumento; }
    public String getProveedorNombre() { return proveedorNombre; }
    public TipoComprobanteCompra getTipo() { return tipo; }
    public String getSerie() { return serie; }
    public int getNumero() { return numero; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public Long getAlmacenId() { return almacenId; }
    public Moneda getMoneda() { return moneda; }
    public BigDecimal getTipoCambio() { return tipoCambio; }
    public BigDecimal getTotalBase() { return totalBase; }
    public BigDecimal getTotalIgv() { return totalIgv; }
    public BigDecimal getTotal() { return total; }
    public String getObservacion() { return observacion; }
    public EstadoCompra getEstado() { return estado; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public List<LineaCompra> getLineas() { return List.copyOf(lineas); }
}
