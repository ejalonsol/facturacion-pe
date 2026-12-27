package pe.facturacion.inventario.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;

class KardexTest {

    static final LocalDate DIA = LocalDate.of(2026, 12, 2);

    static Movimiento entra(String cant, String costo) {
        return Movimiento.entrada(1L, 1L, DIA, OperacionInventario.COMPRA, new BigDecimal(cant),
                costo == null ? null : new BigDecimal(costo), OrigenMovimiento.COMPRA, 1L, "01 F001-1");
    }

    static Movimiento sale(String cant) {
        return Movimiento.salida(1L, 1L, DIA, OperacionInventario.MERMAS, new BigDecimal(cant), OrigenMovimiento.AJUSTE, 2L, "AJ-1");
    }

    @Test
    void costoPromedioPonderado() {
        Saldo s = Saldo.CERO.entrada(new BigDecimal("10"), new BigDecimal("5")).entrada(new BigDecimal("10"), new BigDecimal("7"));
        assertThat(s.cantidad()).isEqualByComparingTo("20");
        assertThat(s.costoPromedio()).isEqualByComparingTo("6");
        assertThat(s.valor()).isEqualByComparingTo("120");
        Saldo despues = s.salida(new BigDecimal("5"), DIA);
        assertThat(despues.valor()).isEqualByComparingTo("90");
        assertThat(despues.costoPromedio()).isEqualByComparingTo("6");
        assertThat(despues.salida(new BigDecimal("15"), DIA)).isEqualTo(Saldo.CERO);
    }

    @Test
    void entradaSobreSaldoCeroConCostoCero() {
        Saldo s = Saldo.CERO.entrada(new BigDecimal("3"), BigDecimal.ZERO);
        assertThat(s.cantidad()).isEqualByComparingTo("3");
        assertThat(s.costoPromedio()).isZero();
    }

    @Test
    void noPermiteStockNegativo() {
        Saldo s = Saldo.CERO.entrada(new BigDecimal("2"), BigDecimal.ONE);
        assertThatThrownBy(() -> s.salida(new BigDecimal("3"), DIA))
                .isInstanceOfSatisfying(StockInsuficienteException.class, e -> {
                    assertThat(e.getDisponible()).isEqualByComparingTo("2");
                    assertThat(e.getRequerido()).isEqualByComparingTo("3");
                    assertThat(e.getFecha()).isEqualTo(DIA);
                    assertThat(e.getMessage()).contains("02/12/2026");
                });
    }

    @Test
    void recalculaYGuardaSaldosYCostoDeSalida() {
        Movimiento a = entra("10", "5"), b = entra("10", "7"), c = sale("5");
        Kardex.Resultado r = Kardex.recalcular(Saldo.CERO, List.of(a, b, c));
        assertThat(r.saldoFinal().valor()).isEqualByComparingTo("90");
        assertThat(c.getCostoUnitario()).isEqualByComparingTo("6");
        assertThat(c.getValor()).isEqualByComparingTo("30");
        assertThat(c.saldo().cantidad()).isEqualByComparingTo("15");
        assertThat(a.saldo().valor()).isEqualByComparingTo("50");
        assertThat(r.transferenciasCambiadas()).isEmpty();
    }

    @Test
    void avisaLasTransferenciasCuyoCostoCambio() {
        Movimiento salida = Movimiento.salida(1L, 1L, DIA, OperacionInventario.TRANSFERENCIA, BigDecimal.ONE,
                OrigenMovimiento.TRANSFERENCIA, 3L, "TR-1");
        salida.enlazar(99L);
        Kardex.Resultado r = Kardex.recalcular(Saldo.CERO, List.of(entra("2", "4"), salida));
        assertThat(r.transferenciasCambiadas()).containsExactly(salida);
        // Sin cambio de costo, no se vuelve a propagar
        assertThat(Kardex.recalcular(Saldo.CERO, List.of(entra("2", "4"), salida)).transferenciasCambiadas()).isEmpty();
    }

    @Test
    void laEntradaDeTransferenciaTomaElCostoDeSuSalida() {
        Movimiento entrada = Movimiento.entrada(1L, 2L, DIA, OperacionInventario.TRANSFERENCIA, new BigDecimal("2"), null,
                OrigenMovimiento.TRANSFERENCIA, 3L, "TR-1");
        assertThat(entrada.getCostoUnitario()).isZero();
        entrada.costoDeTransferencia(new BigDecimal("4.5"));
        assertThat(entrada.getValor()).isEqualByComparingTo("9");
        assertThatThrownBy(() -> entra("1", "1").costoDeTransferencia(BigDecimal.ONE)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void validaLosMovimientos() {
        assertThatThrownBy(() -> entra("0", "1")).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> entra("1", "-1")).hasMessageContaining("negativo");
        assertThatThrownBy(() -> Movimiento.salida(1L, 1L, DIA, OperacionInventario.COMPRA, BigDecimal.ONE, OrigenMovimiento.COMPRA, 1L, "x"))
                .hasMessageContaining("no admite salida");
        assertThatThrownBy(() -> Movimiento.salida(null, 1L, DIA, OperacionInventario.MERMAS, BigDecimal.ONE, OrigenMovimiento.AJUSTE, 1L, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        Movimiento m = entra("1", "1");
        m.anular();
        assertThat(m.isAnulado()).isTrue();
        assertThat(m.getOperacion()).isEqualTo(OperacionInventario.COMPRA);
        assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.COMPRA);
        assertThat(m.getOrigenId()).isEqualTo(1L);
        assertThat(m.getReferencia()).isEqualTo("01 F001-1");
        assertThat(m.getAlmacenId()).isEqualTo(1L);
        assertThat(m.getProductoId()).isEqualTo(1L);
        assertThat(m.getFecha()).isEqualTo(DIA);
    }

    @Test
    void elStockGuardaElSaldo() {
        Stock s = Stock.nuevo(1L, 2L);
        assertThat(s.getCantidad()).isZero();
        s.actualizar(new Saldo(new BigDecimal("3"), new BigDecimal("2"), new BigDecimal("6")));
        assertThat(s.getValor()).isEqualByComparingTo("6");
        assertThat(s.getCostoPromedio()).isEqualByComparingTo("2");
        assertThat(s.getProductoId()).isEqualTo(1L);
        assertThat(s.getAlmacenId()).isEqualTo(2L);
    }

    @Test
    void operacionesDelCatalogo12() {
        assertThat(OperacionInventario.TRANSFERENCIA.admite(Sentido.ENTRADA)).isTrue();
        assertThat(OperacionInventario.TRANSFERENCIA.admite(Sentido.SALIDA)).isTrue();
        assertThat(OperacionInventario.SALDO_INICIAL.admite(Sentido.SALIDA)).isFalse();
        assertThat(OperacionInventario.COMPRA.esDeAjuste()).isFalse();
        assertThat(OperacionInventario.MERMAS.esDeAjuste()).isTrue();
        assertThat(OperacionInventario.MERMAS.codigo()).isEqualTo("13");
        assertThat(new OperacionInventario.Conversor().convertToEntityAttribute("16")).isEqualTo(OperacionInventario.SALDO_INICIAL);
        assertThat(new Sentido.Conversor().convertToDatabaseColumn(Sentido.SALIDA)).isEqualTo("S");
        assertThat(new Sentido.Conversor().convertToEntityAttribute("E")).isEqualTo(Sentido.ENTRADA);
        assertThat(conId(entra("1", "1"), 5L).getId()).isEqualTo(5L);
    }
}
