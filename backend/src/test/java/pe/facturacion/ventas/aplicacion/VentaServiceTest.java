package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.NumeracionComprobantes;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.dominio.ComprobanteAnulado;
import pe.facturacion.ventas.dominio.ComprobanteEmitido;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.EstadoCotizacion;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.SaldoNotas;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.CotizacionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.dominio.Ventas.EMPRESA;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.factura;
import static pe.facturacion.ventas.dominio.Ventas.linea;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VentaServiceTest {

    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZoneId.of("America/Lima"));
    static final ConsultaEmpresas.Emisor EMISOR = new ConsultaEmpresas.Emisor("20131312955", "Andina SAC", null,
            "Av. Lima 1", "andina@test.pe", null, "00-123", 3);

    @Mock ComprobanteVentaRepository comprobantes;
    @Mock CotizacionRepository cotizaciones;
    @Mock DatosDeVenta datos;
    @Mock NumeracionComprobantes numeracion;
    @Mock ConsultaEmpresas empresas;
    @Mock EnvioCorreoService envios;
    @Mock ContextoUsuario contexto;
    @Mock ApplicationEventPublisher eventos;

    VentaService service;

    @BeforeEach
    void preparar() {
        service = new VentaService(comprobantes, cotizaciones, datos, numeracion, empresas, new CalendarioVentas(RELOJ),
                envios, contexto, new PoliticaVentas(), eventos, RELOJ);
        when(contexto.empresaId()).thenReturn(10L);
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        when(empresas.emisor(10L)).thenReturn(EMISOR);
        when(datos.cliente(3L, null)).thenReturn(EMPRESA);
        when(datos.tipoCambio(Moneda.SOLES, HOY)).thenReturn(BigDecimal.ONE);
        when(datos.lineas(anyList(), any())).thenReturn(List.of(linea(GASEOSA, "1", "10")));
        when(numeracion.siguiente(TipoComprobante.FACTURA, "f001")).thenReturn(8);
        when(comprobantes.save(any())).thenAnswer(i -> conId(i.getArgument(0), 70L));
    }

    private VentaService.NuevaVenta nueva(Long cotizacion, String enviarA) {
        return new VentaService.NuevaVenta(TipoComprobante.FACTURA, "f001", HOY, 3L, null, null, 2L, FormaPago.CONTADO,
                List.of(), null, cotizacion, List.of(new LineaPedida(9L, BigDecimal.ONE, null)), enviarA, null);
    }

    @Test
    void emiteConElNumeroDeLaSerieYPublicaLaSalida() {
        ComprobanteVenta v = service.emitir(nueva(null, " "));
        assertThat(v.referencia()).isEqualTo("F001-00000008");
        verify(eventos).publishEvent(any(ComprobanteEmitido.class));
        verify(envios, never()).programar(any(), any());
    }

    @Test
    void desdeUnaCotizacionYConCorreo() {
        Cotizacion cot = conId(Cotizacion.crear(HOY, HOY.plusDays(5), EMPRESA, Moneda.SOLES, null, List.of(linea(GASEOSA, "1", "10"))), 4L);
        when(cotizaciones.findById(4L)).thenReturn(Optional.of(cot));
        ComprobanteVenta v = service.emitir(nueva(4L, "c@test.pe"));
        assertThat(cot.getEstado()).isEqualTo(EstadoCotizacion.FACTURADA);
        assertThat(cot.getComprobanteId()).isEqualTo(70L);
        verify(envios).programar(v, "c@test.pe");
        when(cotizaciones.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.emitir(nueva(5L, null))).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void validaFechaTipoYPermisos() {
        var futura = new VentaService.NuevaVenta(TipoComprobante.FACTURA, "F001", HOY.plusDays(1), 3L, null, null, 2L,
                null, null, null, null, List.of(), null, null);
        assertThatThrownBy(() -> service.emitir(futura)).hasMessageContaining("futura");
        var sinTipo = new VentaService.NuevaVenta(null, "F001", HOY, 3L, null, null, 2L, null, null, null, null, List.of(), null, null);
        assertThatThrownBy(() -> service.emitir(sinTipo)).hasMessageContaining("factura o boleta");
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        assertThatThrownBy(() -> service.emitir(nueva(null, null))).isInstanceOf(PermisoDenegadoException.class);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> service.listar(null, null, null, null, null, null, Pageable.unpaged()))
                .isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void parametrosYConsultas() {
        when(numeracion.activas()).thenReturn(List.of(new NumeracionComprobantes.SerieActiva(TipoComprobante.FACTURA, "F001", 9)));
        when(envios.configurado()).thenReturn(true);
        VentaService.Parametros p = service.parametros();
        assertThat(p.hoy()).isEqualTo(HOY);
        assertThat(p.diasEmisionAtrasada()).isEqualTo(3);
        assertThat(p.series()).hasSize(1);
        assertThat(p.correoConfigurado()).isTrue();
        assertThat(p.cuentaDetracciones()).isTrue();
        assertThat(p.umbralBoletaSinDocumento()).isEqualByComparingTo("700");

        ComprobanteVenta f = factura();
        Page<ComprobanteVenta> pagina = new PageImpl<>(List.of(f));
        when(comprobantes.buscar(eq("%f001%"), any(), any(), any(), any(), any(), any())).thenReturn(pagina);
        assertThat(service.listar("F001", null, false, null, null, null, Pageable.unpaged())).hasSize(1);

        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        when(comprobantes.findByReferenciaIdOrderById(100L)).thenReturn(List.of());
        VentaService.Detalle d = service.obtener(100L);
        assertThat(d.referencia()).isNull();
        ComprobanteVenta nc = conId(ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.ANULACION, "x",
                "FC01", 1, HOY, List.of()), 101L);
        when(comprobantes.findById(101L)).thenReturn(Optional.of(nc));
        assertThat(service.obtener(101L).referencia()).isSameAs(f);
        assertThatThrownBy(() -> service.obtener(999L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void anularRetiraLaSalidaSalvoQueTengaNotas() {
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        ComprobanteVenta f = factura();
        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        when(comprobantes.existsByReferenciaIdAndEstado(100L, EstadoComprobante.EMITIDO)).thenReturn(true);
        assertThatThrownBy(() -> service.anular(100L, 0L, "Error")).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("notas vigentes");
        when(comprobantes.existsByReferenciaIdAndEstado(100L, EstadoComprobante.EMITIDO)).thenReturn(false);
        ComprobanteVenta anulado = service.anular(100L, 0L, "Error");
        assertThat(anulado.getEstado()).isEqualTo(EstadoComprobante.ANULADO);
        assertThat(anulado.getAnuladoPor()).isEqualTo(CONTADOR_10.id());
        verify(eventos).publishEvent(new ComprobanteAnulado(100L));
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> service.anular(100L, 0L, "Error")).isInstanceOf(PermisoDenegadoException.class);
    }
}
