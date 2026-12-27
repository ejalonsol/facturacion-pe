package pe.facturacion.reportes.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.aplicacion.ConsultaCompras;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.reportes.dominio.GeneradorHoja;
import pe.facturacion.reportes.dominio.Hoja;
import pe.facturacion.tesoreria.aplicacion.CarteraService;
import pe.facturacion.tesoreria.aplicacion.OperacionService;
import pe.facturacion.tesoreria.dominio.AntiguedadSaldos;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.dominio.TipoOperacion;
import pe.facturacion.ventas.aplicacion.ConsultaVentas;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.ventas.dominio.Ventas.factura;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportesServiciosTest {

    static final ZoneId LIMA = ZoneId.of("America/Lima");
    static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 12, 20, 10, 0, 0, 0, LIMA).toInstant(), LIMA);
    static final LocalDate HOY = LocalDate.of(2026, 12, 20);
    static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);

    @Mock ConsultaVentas ventas;
    @Mock ConsultaCompras compras;
    @Mock ConsultaEmpresas empresas;
    @Mock GeneradorHoja hojas;
    @Mock CarteraService cartera;
    @Mock OperacionService operaciones;
    @Mock ContextoUsuario contexto;
    RegistroService registros;
    ResumenService resumen;

    @BeforeEach
    void preparar() {
        PoliticaReportes politica = new PoliticaReportes();
        registros = new RegistroService(ventas, compras, empresas, hojas, contexto, politica, RELOJ);
        resumen = new ResumenService(ventas, cartera, operaciones, contexto, politica, RELOJ);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(contexto.empresaId()).thenReturn(10L);
        when(empresas.emisor(10L)).thenReturn(new ConsultaEmpresas.Emisor("20123456789", "Mi Empresa SAC", null, "Av. 1",
                null, null, null, 3));
        when(ventas.delPeriodo(DICIEMBRE.atDay(1), DICIEMBRE.atEndOfMonth()))
                .thenReturn(new ConsultaVentas.Periodo(List.of(factura()), Map.of()));
        when(compras.delPeriodo(DICIEMBRE.atDay(1), DICIEMBRE.atEndOfMonth())).thenReturn(List.of());
        when(hojas.xlsx(any(Hoja.class))).thenReturn(new byte[]{1, 2});
    }

    @Test
    void registrosDelMesYSuExcel() {
        assertThat(registros.ventas(DICIEMBRE).filas()).hasSize(1);
        assertThat(registros.compras(DICIEMBRE).filas()).isEmpty();
        RegistroService.Archivo a = registros.ventasExcel(DICIEMBRE);
        assertThat(a.nombre()).isEqualTo("RegistroVentas_20123456789_202612.xlsx");
        assertThat(a.contenido()).containsExactly(1, 2);
        assertThat(registros.comprasExcel(DICIEMBRE).nombre()).isEqualTo("RegistroCompras_20123456789_202612.xlsx");
    }

    @Test
    void soloContabilidadYPeriodosPasados() {
        assertThatThrownBy(() -> registros.ventas(null)).hasMessageContaining("período");
        assertThatThrownBy(() -> registros.ventas(YearMonth.of(2027, 1))).hasMessageContaining("futuro");
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> registros.compras(DICIEMBRE)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void elResumenMuestraACadaRolLoSuyo() {
        var vacia = new AntiguedadSaldos.Resultado(HOY, List.of(), Map.of());
        when(cartera.antiguedad(TipoCuenta.COBRAR, HOY)).thenReturn(vacia);
        when(cartera.antiguedad(TipoCuenta.PAGAR, HOY)).thenReturn(vacia);
        when(ventas.totales(HOY, HOY)).thenReturn(List.of(new ConsultaVentas.Total(Moneda.SOLES, BigDecimal.TEN, 1)));
        when(ventas.totales(HOY.withDayOfMonth(1), HOY)).thenReturn(List.of());
        when(operaciones.totales(TipoOperacion.COBRO, HOY, HOY)).thenReturn(List.of());
        when(operaciones.totales(TipoOperacion.PAGO, HOY, HOY)).thenReturn(List.of());

        var r = resumen.resumen();
        assertThat(r.hoy()).isEqualTo(HOY);
        assertThat(r.ventasHoy()).hasSize(1);
        assertThat(r.porPagar()).isSameAs(vacia);

        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        var v = resumen.resumen();
        assertThat(v.porCobrar()).isSameAs(vacia);
        assertThat(v.porPagar()).isNull();
        assertThat(v.pagosHoy()).isNull();

        when(contexto.usuario()).thenReturn(ALMACEN_10);
        var a = resumen.resumen();
        assertThat(a.ventasHoy()).isNull();
        assertThat(a.porCobrar()).isNull();
        verify(cartera, never()).antiguedad(TipoCuenta.PAGAR, null);
    }
}
