package pe.facturacion.inventario.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Saldo de un producto en un almacén, valorizado a costo promedio ponderado.
 * <ul>
 *   <li>Entrada: valor = valor + cantidad × costo; promedio = valor ÷ cantidad.</li>
 *   <li>Salida: sale al promedio vigente; el promedio no cambia.</li>
 * </ul>
 * El valor se lleva con 6 decimales para que no se acumulen redondeos; al quedar en cero unidades el
 * valor vuelve a cero. No se admite stock negativo: con él, el costo promedio no tiene sentido.
 */
public record Saldo(BigDecimal cantidad, BigDecimal costoPromedio, BigDecimal valor) {

    public static final Saldo CERO = new Saldo(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    static final int ESCALA = 6;

    /** Saldo tras una entrada de {@code cantidad} unidades a {@code costoUnitario} cada una. */
    public Saldo entrada(BigDecimal cant, BigDecimal costoUnitario) {
        BigDecimal nuevaCantidad = cantidad.add(cant);
        BigDecimal nuevoValor = valor.add(valorDe(cant, costoUnitario));
        return new Saldo(nuevaCantidad, nuevoValor.divide(nuevaCantidad, ESCALA, RoundingMode.HALF_UP), nuevoValor);
    }

    /** Saldo tras una salida al costo promedio. Rechaza dejar el stock en negativo. */
    public Saldo salida(BigDecimal cant, LocalDate fecha) {
        if (cant.compareTo(cantidad) > 0) throw new StockInsuficienteException(fecha, cantidad, cant);
        BigDecimal nuevaCantidad = cantidad.subtract(cant);
        if (nuevaCantidad.signum() == 0) return CERO;
        // Con muchas unidades y un promedio redondeado, el resto podría quedar unas millonésimas bajo cero.
        BigDecimal resto = valor.subtract(valorDe(cant, costoPromedio)).max(BigDecimal.ZERO);
        return new Saldo(nuevaCantidad, costoPromedio, resto);
    }

    static BigDecimal valorDe(BigDecimal cant, BigDecimal costo) {
        return cant.multiply(costo).setScale(ESCALA, RoundingMode.HALF_UP);
    }
}
