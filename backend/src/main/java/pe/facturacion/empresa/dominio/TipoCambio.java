package pe.facturacion.empresa.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Tipo de cambio del dólar de un día, ingresado a mano (compra y venta, 3 decimales). */
@Entity
@Table(name = "tipo_cambio")
public class TipoCambio extends EntidadDeEmpresa {

    @Column(nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal compra;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal venta;

    protected TipoCambio() {}

    /** @param hoy fecha actual: no se registran tipos de cambio de días futuros */
    public static TipoCambio registrar(LocalDate fecha, BigDecimal compra, BigDecimal venta, LocalDate hoy) {
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha");
        if (fecha.isAfter(hoy)) throw new ReglaNegocioException("No se registra el tipo de cambio de un día futuro");
        TipoCambio t = new TipoCambio();
        t.fecha = fecha;
        t.cambiar(compra, venta);
        return t;
    }

    public void cambiar(BigDecimal compra, BigDecimal venta) {
        if (compra == null || venta == null || compra.signum() <= 0 || venta.signum() <= 0) {
            throw new ReglaNegocioException("Compra y venta son mayores que cero");
        }
        if (compra.scale() > 3 || venta.scale() > 3) throw new ReglaNegocioException("Usa como máximo 3 decimales");
        if (venta.compareTo(compra) < 0) throw new ReglaNegocioException("La venta no puede ser menor que la compra");
        this.compra = compra;
        this.venta = venta;
    }

    public LocalDate getFecha() { return fecha; }
    public BigDecimal getCompra() { return compra; }
    public BigDecimal getVenta() { return venta; }
}
