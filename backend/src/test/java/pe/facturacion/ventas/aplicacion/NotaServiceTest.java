package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.NumeracionComprobantes;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.LineaNueva;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.MotivoNotaDebito;
import pe.facturacion.ventas.dominio.NotaCreditoEmitida;
import pe.facturacion.ventas.dominio.SaldoNotas;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.EMISOR;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.RELOJ;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.factura;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotaServiceTest {

    @Mock ComprobanteVentaRepository comprobantes;
    @Mock NumeracionComprobantes numeracion;
    @Mock ConsultaEmpresas empresas;
    @Mock EnvioCorreoService envios;
    @Mock ContextoUsuario contexto;
    @Mock ApplicationEventPublisher eventos;

    NotaService service;
    ComprobanteVenta f;

    @BeforeEach
    void preparar() {
        service = new NotaService(comprobantes, numeracion, empresas, new CalendarioVentas(RELOJ), envios, contexto,
                new PoliticaVentas(), eventos);
        when(contexto.empresaId()).thenReturn(10L);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(empresas.emisor(10L)).thenReturn(EMISOR);
        f = factura();
        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        when(comprobantes.save(any())).thenAnswer(i -> conId(i.getArgument(0), 200L));
        when(numeracion.siguiente(any(), any())).thenReturn(1);
    }

    private NotaService.NuevaNota credito(MotivoNotaCredito motivo, NotaService.LineaNota... lineas) {
        return new NotaService.NuevaNota(100L, TipoComprobante.NOTA_CREDITO, "FC01", HOY, motivo, null, "Sustento",
                List.of(lineas), "c@test.pe");
    }

    @Test
    void devolucionDescuentaLoYaDevueltoYPublicaElReingreso() {
        ComprobanteVenta previa = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM, "x",
                "FC01", 1, HOY, List.of(new LineaNueva(null, BigDecimal.ONE, null, 1)));
        ComprobanteVenta descuento = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DESCUENTO_GLOBAL, "x",
                "FC01", 2, HOY, List.of(new LineaNueva(null, BigDecimal.ONE, BigDecimal.ONE, 2)));
        when(comprobantes.findByReferenciaIdAndTipoAndEstado(100L, TipoComprobante.NOTA_CREDITO, EstadoComprobante.EMITIDO))
                .thenReturn(List.of(previa, descuento));

        NotaService.Disponible d = service.disponible(100L);
        assertThat(d.saldo().devuelto(1)).isEqualByComparingTo("1");
        assertThat(d.saldo().devuelto(2)).as("un descuento no devuelve cantidades").isZero();
        assertThat(d.saldo().acreditado()).isEqualByComparingTo("9.26");

        assertThatThrownBy(() -> service.emitir(credito(MotivoNotaCredito.DEVOLUCION_ITEM,
                new NotaService.LineaNota(1, null, null, new BigDecimal("2"), null)))).hasMessageContaining("quedan 1");
        ComprobanteVenta nc = service.emitir(credito(MotivoNotaCredito.DEVOLUCION_ITEM,
                new NotaService.LineaNota(1, null, null, BigDecimal.ONE, null)));
        assertThat(nc.getReferenciaId()).isEqualTo(100L);
        verify(eventos).publishEvent(any(NotaCreditoEmitida.class));
        verify(envios).programar(nc, "c@test.pe");
    }

    @Test
    void notaDeDebitoYValidaciones() {
        ComprobanteVenta nd = service.emitir(new NotaService.NuevaNota(100L, TipoComprobante.NOTA_DEBITO, "FD01", HOY, null,
                MotivoNotaDebito.INTERESES, "Mora", List.of(new NotaService.LineaNota(null, "Intereses", AfectacionIgv.GRAVADO,
                BigDecimal.ONE, BigDecimal.TEN)), null));
        assertThat(nd.getTotales().getTotal()).isEqualByComparingTo("10");
        assertThatThrownBy(() -> service.emitir(new NotaService.NuevaNota(100L, TipoComprobante.FACTURA, "F001", HOY, null,
                null, "x", null, null))).hasMessageContaining("crédito o de débito");
        assertThatThrownBy(() -> service.emitir(new NotaService.NuevaNota(null, TipoComprobante.NOTA_CREDITO, "FC01", HOY,
                null, null, "x", null, null))).hasMessageContaining("comprobante que modifica");
        when(comprobantes.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.emitir(new NotaService.NuevaNota(9L, TipoComprobante.NOTA_CREDITO, "FC01", HOY,
                null, null, "x", null, null))).isInstanceOf(NoEncontradoException.class);
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> service.disponible(100L)).isInstanceOf(PermisoDenegadoException.class);
    }
}
