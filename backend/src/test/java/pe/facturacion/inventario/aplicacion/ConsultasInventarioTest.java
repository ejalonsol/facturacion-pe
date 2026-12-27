package pe.facturacion.inventario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.dominio.Kardex;
import pe.facturacion.inventario.dominio.Movimiento;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;
import pe.facturacion.inventario.dominio.Saldo;
import pe.facturacion.inventario.dominio.Stock;
import pe.facturacion.inventario.infra.AlmacenRepository;
import pe.facturacion.inventario.infra.MovimientoRepository;
import pe.facturacion.inventario.infra.StockRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConsultasInventarioTest {

    static final LocalDate D1 = LocalDate.of(2026, 12, 1), D2 = D1.plusDays(1);

    @Mock StockRepository stocks;
    @Mock MovimientoRepository movimientos;
    @Mock AlmacenRepository almacenes;
    @Mock CatalogoCompartido catalogo;
    @Mock ContextoUsuario contexto;
    ConsultasInventario consultas;
    Movimiento compra, merma;

    @BeforeEach
    void preparar() {
        consultas = new ConsultasInventario(stocks, movimientos, almacenes, catalogo, contexto, new PoliticaInventario());
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        Almacen pri = conId(Almacen.crear("PRI", "Principal", null), 1L);
        when(almacenes.findById(1L)).thenReturn(Optional.of(pri));
        when(almacenes.findAllById(any())).thenReturn(List.of(pri));
        when(catalogo.resumenes(anyCollection())).thenReturn(Map.of(9L, new ProductoResumen(9L, "GAS-500", "Gaseosa", "NIU",
                AfectacionIgv.GRAVADO, true, new BigDecimal("12"), null, true, null, null, null)));
        compra = conId(Movimiento.entrada(9L, 1L, D1, OperacionInventario.COMPRA, new BigDecimal("10"), new BigDecimal("5"),
                OrigenMovimiento.COMPRA, 1L, "01 F001-00000001"), 1L);
        merma = conId(Movimiento.salida(9L, 1L, D2, OperacionInventario.MERMAS, new BigDecimal("4"), OrigenMovimiento.AJUSTE, 2L, "AJ-000002"), 2L);
        Kardex.recalcular(Saldo.CERO, List.of(compra, merma));
    }

    @Test
    void elStockOcultaCostosAVentas() {
        Stock s = Stock.nuevo(9L, 1L);
        s.actualizar(merma.saldo());
        when(stocks.buscar(any(), any(), anyBoolean(), anyBoolean(), any())).thenReturn(new PageImpl<>(List.of(s)));
        ConsultasInventario.StockFila f = consultas.stock(null, "gas", false, false, Pageable.unpaged()).getContent().get(0);
        assertThat(f.valor()).isEqualByComparingTo("30.00");
        assertThat(f.bajoMinimo()).as("6 < 12").isTrue();
        assertThat(f.producto().codigo()).isEqualTo("GAS-500");
        assertThat(f.almacen().codigo()).isEqualTo("PRI");
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        ConsultasInventario.StockFila v = consultas.stock(null, null, false, false, Pageable.unpaged()).getContent().get(0);
        assertThat(v.cantidad()).isEqualByComparingTo("6");
        assertThat(v.costoPromedio()).isNull();
        assertThat(v.valor()).isNull();
        assertThatThrownBy(() -> consultas.kardex(9L, 1L, D1, D2)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void movimientosConSuSaldo() {
        when(movimientos.buscar(any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(merma, compra)));
        List<ConsultasInventario.MovimientoFila> filas = consultas.movimientos(null, null, null, null, Pageable.unpaged()).getContent();
        assertThat(filas.get(0).valor()).isEqualByComparingTo("20.00");
        assertThat(filas.get(0).operacion()).isEqualTo("13");
        assertThat(filas.get(1).saldoValor()).isEqualByComparingTo("50.00");
    }

    @Test
    void kardexConSaldoInicialYTotales() {
        when(movimientos.anteriores(eq(9L), eq(1L), eq(D2), any())).thenReturn(List.of(compra));
        when(movimientos.entre(9L, 1L, D2, D2)).thenReturn(List.of(merma));
        ConsultasInventario.KardexVista k = consultas.kardex(9L, 1L, D2, D2);
        assertThat(k.saldoInicial().total()).isEqualByComparingTo("50.00");
        assertThat(k.filas()).singleElement().satisfies(f -> {
            assertThat(f.entrada()).isNull();
            assertThat(f.salida().total()).isEqualByComparingTo("20.00");
        });
        assertThat(k.totalSalidas().cantidad()).isEqualByComparingTo("4");
        assertThat(k.totalEntradas().total()).isZero();
        assertThat(k.saldoFinal().total()).isEqualByComparingTo("30.00");

        when(movimientos.anteriores(eq(9L), eq(1L), eq(D1), any())).thenReturn(List.of());
        when(movimientos.entre(9L, 1L, D1, D1)).thenReturn(List.of());
        assertThat(consultas.kardex(9L, 1L, D1, D1).saldoFinal().total()).isZero();

        assertThatThrownBy(() -> consultas.kardex(null, 1L, D1, D2)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> consultas.kardex(9L, 1L, D2, D1)).hasMessageContaining("fechas");
        assertThatThrownBy(() -> consultas.kardex(5L, 1L, D1, D2)).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> consultas.kardex(9L, 2L, D1, D2)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void valorizacionAUnaFecha() {
        when(movimientos.ultimosHasta(D2, 1L)).thenReturn(List.of(merma));
        ConsultasInventario.Valorizacion v = consultas.valorizacion(D2, 1L);
        assertThat(v.total()).isEqualByComparingTo("30.00");
        assertThat(v.almacen().codigo()).isEqualTo("PRI");
        assertThat(v.filas()).singleElement().satisfies(f -> assertThat(f.costoPromedio()).isEqualByComparingTo("5"));
        when(movimientos.ultimosHasta(D2, null)).thenReturn(List.of());
        assertThat(consultas.valorizacion(D2, null).filas()).isEmpty();
        assertThatThrownBy(() -> consultas.valorizacion(null, null)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> consultas.valorizacion(D2, 3L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void valorizacionPorCategoria() {
        Movimiento otro = conId(Movimiento.entrada(8L, 1L, D1, OperacionInventario.COMPRA, new BigDecimal("2"), new BigDecimal("3"),
                OrigenMovimiento.COMPRA, 3L, "01 F001-00000002"), 3L);
        Kardex.recalcular(Saldo.CERO, List.of(otro));
        when(movimientos.ultimosHasta(D2, null)).thenReturn(List.of(merma, otro));
        when(catalogo.resumenes(anyCollection())).thenReturn(Map.of(
                9L, new ProductoResumen(9L, "GAS-500", "Gaseosa", "NIU", AfectacionIgv.GRAVADO, true, null, null, true, null, 4L, "Bebidas"),
                8L, new ProductoResumen(8L, "CLAVO", "Clavo", "NIU", AfectacionIgv.GRAVADO, true, null, null, true, null, null, null)));

        ConsultasInventario.Valorizacion bebidas = consultas.valorizacion(D2, null, new ConsultasInventario.FiltroCategoria.Una(4L));
        assertThat(bebidas.filas()).singleElement().satisfies(f -> assertThat(f.categoria()).isEqualTo("Bebidas"));
        assertThat(bebidas.total()).isEqualByComparingTo("30.00");
        ConsultasInventario.Valorizacion sin = consultas.valorizacion(D2, null, ConsultasInventario.FiltroCategoria.SIN_CATEGORIA);
        assertThat(sin.filas()).singleElement().satisfies(f -> assertThat(f.producto().codigo()).isEqualTo("CLAVO"));
        assertThat(sin.total()).isEqualByComparingTo("6.00");
        assertThat(consultas.valorizacion(D2, null).total()).isEqualByComparingTo("36.00");
        assertThat(consultas.valorizacion(D2, null, new ConsultasInventario.FiltroCategoria.Una(99L)).filas()).isEmpty();
    }
}
