package pe.facturacion.inventario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.inventario.dominio.PeriodoInventario;
import pe.facturacion.inventario.infra.PeriodoRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ADMIN_10;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PeriodoServiceTest {

    static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, ZoneId.of("America/Lima")).toInstant(),
            ZoneId.of("America/Lima"));

    @Mock PeriodoRepository repo;
    @Mock ContextoUsuario contexto;
    PeriodoService service;
    CalendarioInventario calendario;
    PeriodoInventario noviembre;

    @BeforeEach
    void preparar() {
        calendario = new CalendarioInventario(repo, RELOJ);
        service = new PeriodoService(repo, calendario, contexto, new PoliticaInventario(), RELOJ);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        noviembre = PeriodoInventario.de(YearMonth.of(2026, 11));
    }

    @Test
    void sinCierresElSiguienteEsElMesAnterior() {
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.empty());
        when(repo.findAllByOrderByAnioDescMesDesc()).thenReturn(List.of());
        PeriodoService.Estado e = service.estado();
        assertThat(e.cerradoHasta()).isEmpty();
        assertThat(e.siguienteACerrar()).isEqualTo(YearMonth.of(2026, 11));
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(service::estado).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void cierraEnOrden() {
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.empty());
        when(repo.findByAnioAndMes(2026, 11)).thenReturn(Optional.empty());
        PeriodoInventario p = service.cerrar(YearMonth.of(2026, 11));
        assertThat(p.isCerrado()).isTrue();
        assertThat(p.getCerradoPor()).isEqualTo(CONTADOR_10.id());
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.of(p));
        assertThat(service.estado().siguienteACerrar()).isEqualTo(YearMonth.of(2026, 12));
        assertThatThrownBy(() -> service.cerrar(YearMonth.of(2026, 10))).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("12/2026");
        assertThatThrownBy(() -> service.cerrar(YearMonth.of(2027, 1))).hasMessageContaining("futuro");
        assertThatThrownBy(() -> service.cerrar(null)).isInstanceOf(ReglaNegocioException.class);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> service.cerrar(YearMonth.of(2026, 12))).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void soloElAdministradorReabreElUltimoCerrado() {
        noviembre.cerrar(5L, null);
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.of(noviembre));
        when(repo.findByAnioAndMes(2026, 11)).thenReturn(Optional.of(noviembre));
        assertThatThrownBy(() -> service.reabrir(YearMonth.of(2026, 11))).isInstanceOf(PermisoDenegadoException.class);
        when(contexto.usuario()).thenReturn(ADMIN_10);
        assertThatThrownBy(() -> service.reabrir(YearMonth.of(2026, 10))).isInstanceOf(ConflictoException.class);
        assertThat(service.reabrir(YearMonth.of(2026, 11)).isCerrado()).isFalse();
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.reabrir(YearMonth.of(2026, 11))).hasMessageContaining("No hay meses cerrados");
    }

    @Test
    void elCalendarioRechazaFechasFuturasOCerradas() {
        noviembre.cerrar(5L, null);
        when(repo.findFirstByCerradoTrueOrderByAnioDescMesDesc()).thenReturn(Optional.of(noviembre));
        assertThatThrownBy(() -> calendario.comprobarFecha(LocalDate.of(2026, 12, 27))).hasMessageContaining("futura");
        assertThatThrownBy(() -> calendario.comprobarFecha(LocalDate.of(2026, 11, 30)))
                .hasMessageContaining("cerrado hasta 11/2026").hasMessageContaining("30/11/2026");
        calendario.comprobarFecha(LocalDate.of(2026, 12, 1));
        assertThat(calendario.hoy()).isEqualTo(LocalDate.of(2026, 12, 26));
    }
}
