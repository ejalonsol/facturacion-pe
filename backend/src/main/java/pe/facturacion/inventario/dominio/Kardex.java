package pe.facturacion.inventario.dominio;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Recalcula los saldos de un producto en un almacén a partir de una fecha: parte del saldo anterior y
 * vuelve a aplicar, en orden de fecha y de registro, los movimientos siguientes. Lo necesitan un
 * movimiento con fecha anterior a otros y una anulación.
 */
public final class Kardex {

    private Kardex() {}

    /**
     * @param inicial     saldo anterior a la fecha desde la que se recalcula
     * @param movimientos los no anulados desde esa fecha, ordenados por fecha e id
     * @return el saldo final y las salidas por transferencia cuyo costo cambió (su entrada en el otro
     *         almacén debe tomar el costo nuevo)
     */
    public static Resultado recalcular(Saldo inicial, List<Movimiento> movimientos) {
        Saldo saldo = inicial;
        List<Movimiento> transferenciasCambiadas = new ArrayList<>();
        for (Movimiento m : movimientos) {
            BigDecimal costoAntes = m.getCostoUnitario();
            saldo = m.aplicar(saldo);
            if (m.getSentido() == Sentido.SALIDA && m.getContraparteId() != null
                    && costoAntes.compareTo(m.getCostoUnitario()) != 0) {
                transferenciasCambiadas.add(m);
            }
        }
        return new Resultado(saldo, transferenciasCambiadas);
    }

    public record Resultado(Saldo saldoFinal, List<Movimiento> transferenciasCambiadas) {}
}
