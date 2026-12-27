package pe.facturacion.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;

import java.math.BigDecimal;

/** Saldo actual de un producto en un almacén: el del último movimiento. */
@Entity
@Table(name = "stock")
public class Stock extends EntidadDeEmpresa {

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "almacen_id", nullable = false)
    private Long almacenId;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad = BigDecimal.ZERO;

    @Column(name = "costo_promedio", nullable = false, precision = 18, scale = 6)
    private BigDecimal costoPromedio = BigDecimal.ZERO;

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal valor = BigDecimal.ZERO;

    protected Stock() {}

    public static Stock nuevo(Long productoId, Long almacenId) {
        Stock s = new Stock();
        s.productoId = productoId;
        s.almacenId = almacenId;
        return s;
    }

    public void actualizar(Saldo saldo) {
        cantidad = saldo.cantidad();
        costoPromedio = saldo.costoPromedio();
        valor = saldo.valor();
    }

    public Long getProductoId() { return productoId; }
    public Long getAlmacenId() { return almacenId; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getCostoPromedio() { return costoPromedio; }
    public BigDecimal getValor() { return valor; }
}
