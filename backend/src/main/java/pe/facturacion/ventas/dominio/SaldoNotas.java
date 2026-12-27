package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Lo que las notas de crédito vigentes ya rebajaron de un comprobante: cantidad devuelta por línea e
 * importe total acreditado. Una nueva nota no puede pasar de lo que queda.
 */
public record SaldoNotas(Map<Integer, BigDecimal> devueltoPorLinea, BigDecimal acreditado) {

    public static final SaldoNotas NINGUNO = new SaldoNotas(Map.of(), BigDecimal.ZERO);

    public BigDecimal devuelto(int linea) {
        return devueltoPorLinea.getOrDefault(linea, BigDecimal.ZERO);
    }
}
