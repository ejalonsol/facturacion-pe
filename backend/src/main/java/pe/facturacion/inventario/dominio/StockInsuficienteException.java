package pe.facturacion.inventario.dominio;

import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Una salida dejaría el stock en negativo. El servicio añade el producto y el almacén al mensaje. */
public class StockInsuficienteException extends ReglaNegocioException {

    private final LocalDate fecha;
    private final BigDecimal disponible;
    private final BigDecimal requerido;

    public StockInsuficienteException(LocalDate fecha, BigDecimal disponible, BigDecimal requerido) {
        super("Stock insuficiente el " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ": hay " + disponible.stripTrailingZeros().toPlainString()
                + " y se necesitan " + requerido.stripTrailingZeros().toPlainString());
        this.fecha = fecha;
        this.disponible = disponible;
        this.requerido = requerido;
    }

    public LocalDate getFecha() { return fecha; }
    public BigDecimal getDisponible() { return disponible; }
    public BigDecimal getRequerido() { return requerido; }
}
