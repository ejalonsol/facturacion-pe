package pe.facturacion.compras.dominio;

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

/** Línea de un comprobante de compra. Se crea con la compra y no cambia. */
@Entity
@Table(name = "comprobante_compra_linea")
public class LineaCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compra_id")
    private ComprobanteCompra compra;

    @Column(nullable = false)
    private int numero;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_descripcion", nullable = false, length = 250)
    private String productoDescripcion;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 20, scale = 10)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal importe;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal base;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal igv;

    @Column(name = "costo_unitario", nullable = false, precision = 18, scale = 6)
    private BigDecimal costoUnitario;

    @Column(name = "precio_venta", nullable = false, precision = 20, scale = 10)
    private BigDecimal precioVenta;

    @Column(name = "controla_stock", nullable = false)
    private boolean controlaStock;

    protected LineaCompra() {}

    LineaCompra(ComprobanteCompra compra, int numero, LineaNueva l, Importes i, BigDecimal precioVenta) {
        this.compra = compra;
        this.numero = numero;
        this.productoId = l.productoId();
        this.productoCodigo = l.codigo();
        this.productoDescripcion = l.descripcion();
        this.cantidad = l.cantidad();
        this.precioUnitario = l.precioUnitario();
        this.importe = i.importe();
        this.base = i.base();
        this.igv = i.igv();
        this.costoUnitario = i.costoUnitario();
        this.precioVenta = precioVenta;
        this.controlaStock = l.controlaStock();
    }

    /** Importes de una línea, calculados por {@link ComprobanteCompra}. */
    record Importes(BigDecimal importe, BigDecimal base, BigDecimal igv, BigDecimal costoUnitario) {}

    public Long getId() { return id; }
    public int getNumero() { return numero; }
    public Long getProductoId() { return productoId; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoDescripcion() { return productoDescripcion; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getImporte() { return importe; }
    public BigDecimal getBase() { return base; }
    public BigDecimal getIgv() { return igv; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public boolean isControlaStock() { return controlaStock; }
}
