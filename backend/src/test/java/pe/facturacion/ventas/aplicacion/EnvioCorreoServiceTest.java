package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.EnviadorCorreo;
import pe.facturacion.ventas.dominio.EnvioCorreo;
import pe.facturacion.ventas.dominio.GeneradorPdf;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.CotizacionRepository;
import pe.facturacion.ventas.infra.EnvioCorreoRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.EMISOR;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.RELOJ;
import static pe.facturacion.ventas.dominio.Ventas.factura;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EnvioCorreoServiceTest {

    @Mock EnvioCorreoRepository envios;
    @Mock ComprobanteVentaRepository comprobantes;
    @Mock CotizacionRepository cotizaciones;
    @Mock ConsultaEmpresas empresas;
    @Mock GeneradorPdf generador;
    @Mock EnviadorCorreo enviador;
    @Mock ContextoUsuario contexto;
    @Mock ApplicationEventPublisher eventos;
    @Mock PlatformTransactionManager transacciones;

    EnvioCorreoService service;
    ComprobanteVenta f;
    EnvioCorreo envio;

    @BeforeEach
    void preparar() {
        ImpresionVentas impresion = new ImpresionVentas(comprobantes, cotizaciones, empresas, generador, contexto, new PoliticaVentas());
        service = new EnvioCorreoService(envios, comprobantes, impresion, empresas, enviador, contexto, new PoliticaVentas(),
                eventos, transacciones, RELOJ);
        when(contexto.empresaId()).thenReturn(10L);
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        f = factura();
        ReflectionTestUtils.setField(f, "empresaId", 10L);
        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        when(empresas.emisor(10L)).thenReturn(EMISOR);
        when(empresas.logo(10L)).thenReturn(Optional.empty());
        when(generador.generar(any())).thenReturn("%PDF".getBytes());
        envio = conId(EnvioCorreo.programar(100L, "c@test.pe"), 5L);
        when(envios.save(any())).thenReturn(envio);
        when(envios.findById(5L)).thenReturn(Optional.of(envio));
    }

    @Test
    void reenviaYPublicaElEventoParaDespuesDelCommit() {
        assertThat(service.reenviar(100L, "c@test.pe")).isSameAs(envio);
        verify(eventos).publishEvent(new EnvioCorreoService.EnvioProgramado(5L));
        when(envios.findByComprobanteIdOrderByIdDesc(100L)).thenReturn(List.of(envio));
        assertThat(service.deComprobante(100L)).containsExactly(envio);
        when(comprobantes.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.reenviar(9L, "c@test.pe")).isInstanceOf(NoEncontradoException.class);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> service.deComprobante(100L)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void enviaConElPdfAdjuntoYLoAnota() {
        when(enviador.configurado()).thenReturn(true);
        assertThat(service.configurado()).isTrue();
        service.alConfirmarse(new EnvioCorreoService.EnvioProgramado(5L));
        verify(enviador).enviar(org.mockito.ArgumentMatchers.argThat(c -> c.para().equals("c@test.pe")
                && c.nombreAdjunto().equals("F001-1.pdf") && c.asunto().contains("Factura F001-00000001")
                && c.texto().contains("Cliente SAC") && c.responderA().equals("andina@test.pe")));
        assertThat(envio.getEstado()).isEqualTo(EnvioCorreo.Estado.ENVIADO);
        // Ya enviado: no se repite
        service.procesar(5L);
        verify(enviador, org.mockito.Mockito.times(1)).enviar(any());
    }

    @Test
    void siFallaQuedaPendienteConElError() {
        doThrow(new IllegalStateException("SMTP caído")).when(enviador).enviar(any());
        service.procesar(5L);
        assertThat(envio.getEstado()).isEqualTo(EnvioCorreo.Estado.PENDIENTE);
        assertThat(envio.getUltimoError()).isEqualTo("SMTP caído");
        // Si el comprobante no se puede cargar, también se anota y no se envía nada
        when(comprobantes.findById(100L)).thenReturn(Optional.empty());
        service.procesar(5L);
        assertThat(envio.getIntentos()).isEqualTo(2);
        verify(enviador, org.mockito.Mockito.times(1)).enviar(any());
        when(envios.findById(6L)).thenReturn(Optional.empty());
        service.procesar(6L);
        verify(envios, never()).delete(any());
    }
}
