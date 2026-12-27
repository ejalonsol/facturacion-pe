package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;

/**
 * Qué se vende, cuánto y sus importes, calculados al crearse con la regla de su afectación.
 * Lo comparten las líneas de comprobantes y de cotizaciones.
 */
@Embeddable
public class DetalleLinea {

    @Column(name = "producto_id")
    private Long productoId;

    @Column(length = 30)
    private String codigo;

    @Column(nullable = false, length = 250)
    private String descripcion;

    @Column(nullable = false, columnDefinition = "char(3)")
    private String unidad;

    @Column(nullable = false, columnDefinition = "char(2)")
    private AfectacionIgv afectacion;

    @Column(name = "controla_stock", nullable = false)
    private boolean controlaStock;

    @Column(columnDefinition = "char(3)")
    private CodigoDetraccion detraccion;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 20, scale = 10)
    private BigDecimal precioUnitario;

    @Column(name = "valor_unitario", nullable = false, precision = 20, scale = 10)
    private BigDecimal valorUnitario;

    @Column(name = "valor_venta", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorVenta;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal igv;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal importe;

    protected DetalleLinea() {}

    /** @param n número de línea, para los mensajes */
    public static DetalleLinea de(int n, Concepto c, BigDecimal cantidad, BigDecimal precio) {
        String linea = "Línea " + n + ": ";
        String descripcion = Textos.obligatorio(c.descripcion(), linea + "indica la descripción");
        if (descripcion.length() > 250) throw new ReglaNegocioException(linea + "la descripción tiene como máximo 250 caracteres");
        if (c.afectacion() == null) throw new ReglaNegocioException(linea + "indica la afectación del IGV");
        if (cantidad == null || cantidad.signum() <= 0) throw new ReglaNegocioException(linea + "la cantidad debe ser mayor que cero");
        if (cantidad.stripTrailingZeros().scale() > 4) throw new ReglaNegocioException(linea + "la cantidad tiene como máximo 4 decimales");
        if (precio == null || precio.signum() <= 0) {
            throw new ReglaNegocioException(linea + "el precio debe ser mayor que cero (las operaciones gratuitas aún no están disponibles)");
        }
        if (precio.stripTrailingZeros().scale() > Redondeo.DECIMALES_UNITARIO) {
            throw new ReglaNegocioException(linea + "el precio tiene como máximo 10 decimales");
        }
        DetalleLinea d = new DetalleLinea();
        d.productoId = c.productoId();
        d.codigo = c.codigo();
        d.descripcion = descripcion;
        d.unidad = c.unidad() == null ? Concepto.UNIDAD_SERVICIO : c.unidad();
        d.afectacion = c.afectacion();
        d.controlaStock = c.controlaStock();
        d.detraccion = c.detraccion();
        d.cantidad = cantidad;
        d.precioUnitario = Redondeo.unitario(precio);
        ImportesLinea i = ReglaAfectacionIgv.para(c.afectacion()).calcular(cantidad, precio);
        d.valorUnitario = i.valorUnitario();
        d.valorVenta = i.valorVenta();
        d.igv = i.igv();
        d.importe = i.importe();
        return d;
    }

    public Concepto concepto() {
        return new Concepto(productoId, codigo, descripcion, unidad, afectacion, controlaStock, detraccion);
    }

    public Long getProductoId() { return productoId; }
    public String getCodigo() { return codigo; }
    public String getDescripcion() { return descripcion; }
    public String getUnidad() { return unidad; }
    public AfectacionIgv getAfectacion() { return afectacion; }
    public boolean isControlaStock() { return controlaStock; }
    public CodigoDetraccion getDetraccion() { return detraccion; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getValorUnitario() { return valorUnitario; }
    public BigDecimal getValorVenta() { return valorVenta; }
    public BigDecimal getIgv() { return igv; }
    public BigDecimal getImporte() { return importe; }
}
