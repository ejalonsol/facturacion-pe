package pe.facturacion.inventario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.CompraRegistrada;
import pe.facturacion.inventario.dominio.DocumentoInventario;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;
import pe.facturacion.inventario.dominio.Sentido;
import pe.facturacion.inventario.infra.DocumentoInventarioRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DocumentoInventarioServiceTest {

    static final LocalDate DIA = LocalDate.of(2026, 12, 2);
    static final List<DocumentoInventario.Linea> UNA = List.of(new DocumentoInventario.Linea(9L, BigDecimal.ONE, BigDecimal.TEN));

    @Mock DocumentoInventarioRepository repo;
    @Mock MotorInventario motor;
    @Mock ContextoUsuario contexto;
    DocumentoInventarioService service;

    @BeforeEach
    void preparar() {
        service = new DocumentoInventarioService(repo, motor, contexto, new PoliticaInventario());
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        when(repo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 4L));
    }

    @Test
    void ajustesDeEntradaYSalidaVanAlMotor() {
        DocumentoInventario e = service.registrarAjuste(DIA, 1L, OperacionInventario.SALDO_INICIAL, Sentido.ENTRADA, null, UNA);
        verify(motor).entradas(eq(1L), eq(DIA), eq(OperacionInventario.SALDO_INICIAL), eq(OrigenMovimiento.AJUSTE), eq(4L),
                eq("AJ-000004"), anyList());
        assertThat(e.referencia()).isEqualTo("AJ-000004");
        service.registrarAjuste(DIA, 1L, OperacionInventario.MERMAS, Sentido.SALIDA, null, UNA);
        verify(motor).salidas(eq(1L), eq(DIA), eq(OperacionInventario.MERMAS), eq(OrigenMovimiento.AJUSTE), eq(4L),
                eq("AJ-000004"), anyList());
    }

    @Test
    void transferenciaYAnulacion() {
        DocumentoInventario t = service.registrarTransferencia(DIA, 1L, 2L, null, UNA);
        verify(motor).transferencia(eq(1L), eq(2L), eq(DIA), eq(4L), eq("TR-000004"), anyList());
        when(repo.findById(4L)).thenReturn(Optional.of(t));
        service.anular(4L, null, "Error");
        assertThat(t.isAnulado()).isTrue();
        verify(motor).anular(OrigenMovimiento.TRANSFERENCIA, 4L);
        assertThatThrownBy(() -> service.anular(5L, null, "x")).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void consultarEsDeAlmacenYContabilidad() {
        DocumentoInventario t = conId(DocumentoInventario.transferencia(DIA, 1L, 2L, null, UNA), 4L);
        when(repo.findById(4L)).thenReturn(Optional.of(t));
        when(repo.buscar(any(), any(), any())).thenReturn(Page.empty());
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        assertThat(service.obtener(4L).getLineas()).hasSize(1);
        assertThat(service.listar(null, null, Pageable.unpaged())).isEmpty();
        assertThatThrownBy(() -> service.registrarAjuste(DIA, 1L, OperacionInventario.MERMAS, Sentido.SALIDA, null, UNA))
                .isInstanceOf(PermisoDenegadoException.class);
        verifyNoInteractions(motor);
    }

    @Test
    void lasComprasEntranAlKardex() {
        MotorInventario m = mock(MotorInventario.class);
        EntradasDeCompras escucha = new EntradasDeCompras(m);
        escucha.alRegistrar(new CompraRegistrada(7L, 1L, DIA, "01 F001-00000001",
                List.of(new CompraRegistrada.Entrada(9L, BigDecimal.TEN, new BigDecimal("5")))));
        verify(m).entradas(eq(1L), eq(DIA), eq(OperacionInventario.COMPRA), eq(OrigenMovimiento.COMPRA), eq(7L),
                eq("01 F001-00000001"), eq(List.of(new MotorInventario.Linea(9L, BigDecimal.TEN, new BigDecimal("5")))));
        escucha.alRegistrar(new CompraRegistrada(8L, 1L, DIA, "x", List.of()));
        verify(m, never()).entradas(any(), any(), any(), any(), eq(8L), any(), any());
        escucha.alAnular(new CompraAnulada(7L));
        verify(m).anular(OrigenMovimiento.COMPRA, 7L);
    }
}
