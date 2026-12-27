package pe.facturacion.inventario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Pageable;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.dominio.Movimiento;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;
import pe.facturacion.inventario.dominio.Stock;
import pe.facturacion.inventario.infra.AlmacenRepository;
import pe.facturacion.inventario.infra.MovimientoRepository;
import pe.facturacion.inventario.infra.StockRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.conId;

/** El motor con repositorios en memoria: así se prueban el recálculo y la propagación entre almacenes. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MotorInventarioTest {

    static final LocalDate D1 = LocalDate.of(2026, 12, 1), D2 = D1.plusDays(1), D3 = D1.plusDays(2);
    static final long PRI = 1, SEC = 2, GAS = 9, SERV = 8;

    @Mock MovimientoRepository movimientos;
    @Mock StockRepository stocks;
    @Mock AlmacenRepository almacenes;
    @Mock CatalogoCompartido catalogo;
    @Mock CalendarioInventario calendario;

    final List<Movimiento> guardados = new ArrayList<>();
    final Map<String, Stock> stockPorClave = new HashMap<>();
    final AtomicLong ids = new AtomicLong();
    Almacen principal, secundario;
    MotorInventario motor;

    @BeforeEach
    void preparar() {
        motor = new MotorInventario(movimientos, stocks, almacenes, catalogo, calendario);
        principal = conId(Almacen.crear("PRI", "Principal", null), PRI);
        secundario = conId(Almacen.crear("SEC", "Secundario", null), SEC);
        when(almacenes.findById(PRI)).thenReturn(Optional.of(principal));
        when(almacenes.findById(SEC)).thenReturn(Optional.of(secundario));
        when(catalogo.resumenes(anyCollection())).thenAnswer(i -> {
            Map<Long, ProductoResumen> r = new HashMap<>();
            for (Object id : (Collection<?>) i.getArgument(0)) {
                long p = (Long) id;
                if (p == GAS || p == SERV) r.put(p, new ProductoResumen(p, p == GAS ? "GAS-500" : "FLETE", "x", "NIU",
                        AfectacionIgv.GRAVADO, p == GAS, null, null, true, null, null, null));
            }
            return r;
        });
        when(movimientos.save(any())).thenAnswer(i -> guardar(i.getArgument(0)));
        when(movimientos.saveAll(any())).thenAnswer(i -> {
            List<Movimiento> l = new ArrayList<>();
            for (Object m : (Iterable<?>) i.getArgument(0)) l.add(guardar((Movimiento) m));
            return l;
        });
        when(movimientos.findById(anyLong())).thenAnswer(i -> guardados.stream()
                .filter(m -> m.getId().equals(i.getArgument(0))).findFirst());
        when(movimientos.anteriores(anyLong(), anyLong(), any(), any(Pageable.class))).thenAnswer(i -> {
            LocalDate f = i.getArgument(2);
            return vigentes(i.getArgument(0), i.getArgument(1), m -> m.getFecha().isBefore(f)).reversed();
        });
        when(movimientos.desde(anyLong(), anyLong(), any())).thenAnswer(i -> {
            LocalDate f = i.getArgument(2);
            return vigentes(i.getArgument(0), i.getArgument(1), m -> !m.getFecha().isBefore(f));
        });
        when(movimientos.findByOrigenAndOrigenIdAndAnuladoFalse(any(), anyLong())).thenAnswer(i -> guardados.stream()
                .filter(m -> !m.isAnulado() && m.getOrigen() == i.getArgument(0) && m.getOrigenId().equals(i.getArgument(1))).toList());
        when(stocks.paraActualizar(anyLong(), anyLong())).thenAnswer(i ->
                Optional.ofNullable(stockPorClave.get(i.getArgument(0) + "/" + i.getArgument(1))));
        when(stocks.saveAndFlush(any())).thenAnswer(i -> {
            Stock s = i.getArgument(0);
            stockPorClave.put(s.getProductoId() + "/" + s.getAlmacenId(), s);
            return s;
        });
    }

    private Movimiento guardar(Movimiento m) {
        if (m.getId() == null) {
            conId(m, ids.incrementAndGet());
            guardados.add(m);
        }
        return m;
    }

    private List<Movimiento> vigentes(long producto, long almacen, Predicate<Movimiento> filtro) {
        return new ArrayList<>(guardados.stream()
                .filter(m -> !m.isAnulado() && m.getProductoId() == producto && m.getAlmacenId() == almacen && filtro.test(m))
                .sorted(Comparator.comparing(Movimiento::getFecha).thenComparing(Movimiento::getId)).toList());
    }

    private Stock stock(long almacen) {
        return stockPorClave.get(GAS + "/" + almacen);
    }

    private void compra(long origenId, LocalDate fecha, String cant, String costo) {
        motor.entradas(PRI, fecha, OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, origenId, "01 F001-" + origenId,
                List.of(new MotorInventario.Linea(GAS, new BigDecimal(cant), new BigDecimal(costo))));
    }

    @Test
    void entradasYSalidasActualizanElStockAPromedio() {
        compra(1, D1, "10", "5");
        compra(2, D2, "10", "7");
        assertThat(stock(PRI).getCostoPromedio()).isEqualByComparingTo("6");
        motor.salidas(PRI, D3, OperacionInventario.MERMAS, OrigenMovimiento.AJUSTE, 3L, "AJ-3",
                List.of(new MotorInventario.Linea(GAS, new BigDecimal("5"), null)));
        assertThat(stock(PRI).getCantidad()).isEqualByComparingTo("15");
        assertThat(stock(PRI).getValor()).isEqualByComparingTo("90");
    }

    @Test
    void unaEntradaSinCostoTomaElPromedioDelDia() {
        compra(1, D1, "10", "5");
        motor.entradas(PRI, D2, OperacionInventario.OTROS, OrigenMovimiento.AJUSTE, 2L, "AJ-2",
                List.of(new MotorInventario.Linea(GAS, new BigDecimal("2"), null)));
        assertThat(stock(PRI).getCostoPromedio()).isEqualByComparingTo("5");
        assertThat(stock(PRI).getCantidad()).isEqualByComparingTo("12");
    }

    @Test
    void laSalidaSinStockNombraProductoYAlmacen() {
        compra(1, D1, "1", "5");
        assertThatThrownBy(() -> motor.salidas(PRI, D2, OperacionInventario.MERMAS, OrigenMovimiento.AJUSTE, 2L, "AJ-2",
                List.of(new MotorInventario.Linea(GAS, new BigDecimal("2"), null))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageStartingWith("GAS-500 en PRI: ");
    }

    @Test
    void unMovimientoConFechaAnteriorRecalculaYPropagaLaTransferencia() {
        compra(1, D2, "10", "6");
        motor.transferencia(PRI, SEC, D3, 5L, "TR-5", List.of(new MotorInventario.Linea(GAS, new BigDecimal("5"), null)));
        assertThat(stock(SEC).getCostoPromedio()).isEqualByComparingTo("6");
        compra(2, D1, "10", "4"); // fecha anterior: promedio 5
        assertThat(stock(PRI).getValor()).isEqualByComparingTo("75");
        assertThat(stock(SEC).getCostoPromedio()).as("la entrada tomó el costo nuevo").isEqualByComparingTo("5");
        assertThat(stock(SEC).getValor()).isEqualByComparingTo("25");
    }

    @Test
    void anularRetiraLosMovimientosYRecalcula() {
        compra(1, D1, "10", "4");
        compra(2, D2, "10", "6");
        motor.anular(OrigenMovimiento.COMPRA, 1L);
        assertThat(stock(PRI).getCantidad()).isEqualByComparingTo("10");
        assertThat(stock(PRI).getCostoPromedio()).isEqualByComparingTo("6");
        motor.anular(OrigenMovimiento.COMPRA, 1L); // nada que anular: no falla
        motor.salidas(PRI, D3, OperacionInventario.MERMAS, OrigenMovimiento.AJUSTE, 3L, "AJ-3",
                List.of(new MotorInventario.Linea(GAS, new BigDecimal("10"), null)));
        assertThatThrownBy(() -> motor.anular(OrigenMovimiento.COMPRA, 2L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void validaFechaAlmacenYProductos() {
        assertThatThrownBy(() -> motor.entradas(PRI, D1, OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, 1L, "x", List.of()))
                .hasMessageContaining("al menos");
        assertThatThrownBy(() -> motor.entradas(PRI, D1, OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, 1L, "x",
                List.of(new MotorInventario.Linea(SERV, BigDecimal.ONE, BigDecimal.ONE)))).hasMessageContaining("no controla stock");
        assertThatThrownBy(() -> motor.entradas(PRI, D1, OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, 1L, "x",
                List.of(new MotorInventario.Linea(77L, BigDecimal.ONE, BigDecimal.ONE)))).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> motor.entradas(99L, D1, OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, 1L, "x",
                List.of(new MotorInventario.Linea(GAS, BigDecimal.ONE, BigDecimal.ONE)))).isInstanceOf(NoEncontradoException.class);
        secundario.desactivar();
        assertThatThrownBy(() -> motor.transferencia(PRI, SEC, D1, 1L, "TR", List.of(new MotorInventario.Linea(GAS, BigDecimal.ONE, null))))
                .hasMessageContaining("SEC está inactivo");
        doThrow(new ReglaNegocioException("cerrado")).when(calendario).comprobarFecha(D1);
        assertThatThrownBy(() -> compra(1, D1, "1", "1")).hasMessage("cerrado");
    }
}
