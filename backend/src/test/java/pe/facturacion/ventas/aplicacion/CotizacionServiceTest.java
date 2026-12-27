package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.EstadoCotizacion;
import pe.facturacion.ventas.infra.CotizacionRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.RELOJ;
import static pe.facturacion.ventas.dominio.Ventas.EMPRESA;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.linea;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CotizacionServiceTest {

    @Mock CotizacionRepository cotizaciones;
    @Mock DatosDeVenta datos;
    @Mock ContextoUsuario contexto;

    CotizacionService service;

    @BeforeEach
    void preparar() {
        service = new CotizacionService(cotizaciones, datos, new CalendarioVentas(RELOJ), contexto, new PoliticaVentas());
        when(contexto.empresaId()).thenReturn(10L);
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        when(datos.cliente(any(), any())).thenReturn(EMPRESA);
        when(datos.tipoCambio(any(), any())).thenReturn(BigDecimal.ONE);
        when(datos.lineas(anyList(), any())).thenReturn(List.of(linea(GASEOSA, "1", "10")));
        when(cotizaciones.save(any())).thenAnswer(i -> conId(i.getArgument(0), 7L));
    }

    @Test
    void creaConValidezPorDefectoYSeAnula() {
        Cotizacion c = service.crear(new CotizacionService.NuevaCotizacion(null, null, 3L, null, null, null,
                List.of(new LineaPedida(9L, BigDecimal.ONE, null))));
        assertThat(c.getFecha()).isEqualTo(HOY);
        assertThat(c.getValidaHasta()).isEqualTo(HOY.plusDays(CotizacionService.DIAS_VALIDEZ_POR_DEFECTO));
        assertThat(c.getMoneda()).isEqualTo(Moneda.SOLES);
        when(cotizaciones.findById(7L)).thenReturn(Optional.of(c));
        assertThat(service.obtener(7L)).isSameAs(c);
        assertThat(service.anular(7L, 0L).getEstado()).isEqualTo(EstadoCotizacion.ANULADA);
        when(cotizaciones.buscar(any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(c)));
        assertThat(service.listar("cliente", null, null, null, Pageable.unpaged())).hasSize(1);
        assertThat(service.hoy()).isEqualTo(HOY);
        assertThatThrownBy(() -> service.obtener(8L)).isInstanceOf(NoEncontradoException.class);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        assertThatThrownBy(() -> service.obtener(7L)).isInstanceOf(PermisoDenegadoException.class);
    }
}
