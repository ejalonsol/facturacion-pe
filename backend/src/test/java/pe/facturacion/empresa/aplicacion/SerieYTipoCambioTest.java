package pe.facturacion.empresa.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.empresa.infra.SerieRepository;
import pe.facturacion.empresa.infra.TipoCambioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ADMIN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SerieYTipoCambioTest {

    static final LocalDate HOY = LocalDate.of(2026, 12, 26);

    @Mock SerieRepository seriesRepo;
    @Mock TipoCambioRepository tiposRepo;
    @Mock ContextoUsuario contexto;
    SerieService series;
    TipoCambioService tipos;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-26T15:00:00Z"), ZoneId.of("America/Lima"));
        series = new SerieService(seriesRepo, contexto, new PoliticaEmpresa());
        tipos = new TipoCambioService(tiposRepo, contexto, new PoliticaEmpresa(), reloj);
        when(seriesRepo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
        when(tiposRepo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
    }

    @Test
    void seriesConFormatoSunatSoloParaAdministradores() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        Serie f = series.crear(TipoComprobante.FACTURA, " f001 ", 120);
        assertThat(f.getSerie()).isEqualTo("F001");
        assertThat(f.getCorrelativo()).isEqualTo(120);
        assertThat(f.getTipo().codigo()).isEqualTo("01");
        assertThat(Serie.registrar(TipoComprobante.NOTA_CREDITO, "B001", 0).getSerie()).isEqualTo("B001");

        assertThatThrownBy(() -> series.crear(TipoComprobante.BOLETA, "F001", 0)).hasMessageContaining("empieza por B");
        assertThatThrownBy(() -> series.crear(TipoComprobante.FACTURA, "F01", 0)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> series.crear(TipoComprobante.FACTURA, "F002", -1)).hasMessageContaining("correlativo");
        assertThatThrownBy(() -> series.crear(null, "F002", 0)).hasMessageContaining("tipo");
        when(seriesRepo.existsByTipoAndSerie(TipoComprobante.FACTURA, "F001")).thenReturn(true);
        assertThatThrownBy(() -> series.crear(TipoComprobante.FACTURA, "F001", 0)).isInstanceOf(ConflictoException.class);

        when(seriesRepo.findById(1L)).thenReturn(Optional.of(f));
        assertThat(series.cambiarEstado(1L, 0L, false).isActivo()).isFalse();
        assertThat(series.cambiarEstado(1L, null, true).isActivo()).isTrue();
        assertThatThrownBy(() -> series.cambiarEstado(2L, null, true)).isInstanceOf(NoEncontradoException.class);
        when(seriesRepo.findAllByOrderByTipoAscSerieAsc()).thenReturn(List.of(f));
        assertThat(series.listar()).containsExactly(f);

        when(contexto.usuario()).thenReturn(CONTADOR_10);
        assertThatThrownBy(() -> series.crear(TipoComprobante.FACTURA, "F009", 0)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void tipoDeCambioDiarioLoRegistraContabilidad() {
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        TipoCambio t = tipos.registrar(HOY, new BigDecimal("3.712"), new BigDecimal("3.725"));
        assertThat(t.getFecha()).isEqualTo(HOY);
        assertThat(t.getCompra()).isEqualByComparingTo("3.712");
        assertThat(t.getVenta()).isEqualByComparingTo("3.725");

        assertThatThrownBy(() -> tipos.registrar(HOY.plusDays(1), BigDecimal.ONE, BigDecimal.ONE)).hasMessageContaining("futuro");
        assertThatThrownBy(() -> tipos.registrar(null, BigDecimal.ONE, BigDecimal.ONE)).hasMessageContaining("fecha");
        assertThatThrownBy(() -> tipos.registrar(HOY.minusDays(1), new BigDecimal("3.8"), new BigDecimal("3.7")))
                .hasMessageContaining("menor");
        assertThatThrownBy(() -> tipos.registrar(HOY.minusDays(1), BigDecimal.ZERO, BigDecimal.ONE)).hasMessageContaining("mayores");
        assertThatThrownBy(() -> tipos.registrar(HOY.minusDays(1), null, BigDecimal.ONE)).hasMessageContaining("mayores");
        assertThatThrownBy(() -> tipos.registrar(HOY.minusDays(1), new BigDecimal("3.7121"), new BigDecimal("3.8")))
                .hasMessageContaining("3 decimales");
        when(tiposRepo.existsByFecha(HOY)).thenReturn(true);
        assertThatThrownBy(() -> tipos.registrar(HOY, BigDecimal.ONE, BigDecimal.ONE)).isInstanceOf(ConflictoException.class);

        when(tiposRepo.findById(1L)).thenReturn(Optional.of(t));
        assertThat(tipos.actualizar(1L, 0L, new BigDecimal("3.700"), new BigDecimal("3.710")).getVenta()).isEqualByComparingTo("3.71");
        assertThatThrownBy(() -> tipos.actualizar(2L, null, BigDecimal.ONE, BigDecimal.ONE)).isInstanceOf(NoEncontradoException.class);

        when(tiposRepo.findByFecha(HOY)).thenReturn(Optional.of(t));
        assertThat(tipos.delDia(HOY)).contains(t);
        when(tiposRepo.findAllByOrderByFechaDesc(any())).thenReturn(Page.empty());
        assertThat(tipos.listar(Pageable.unpaged())).isEmpty();

        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> tipos.registrar(HOY.minusDays(2), BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(PermisoDenegadoException.class);
    }
}
