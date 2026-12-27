package pe.facturacion.compras.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.CompraRegistrada;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.EstadoCompra;
import pe.facturacion.compras.dominio.TipoComprobanteCompra;
import pe.facturacion.compras.infra.ComprobanteCompraRepository;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.TipoCambioService;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.terceros.aplicacion.ProveedorService;
import pe.facturacion.terceros.dominio.DatosTercero;
import pe.facturacion.terceros.dominio.Proveedor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CompraServiceTest {

    static final ZoneId LIMA = ZoneId.of("America/Lima");
    static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, LIMA).toInstant(), LIMA);
    static final LocalDate DIA = LocalDate.of(2026, 12, 2);

    @Mock ComprobanteCompraRepository repo;
    @Mock ProveedorService proveedores;
    @Mock CatalogoCompartido catalogo;
    @Mock ConsultaEmpresas empresas;
    @Mock TipoCambioService tiposCambio;
    @Mock ContextoUsuario contexto;
    @Mock ApplicationEventPublisher eventos;
    CompraService service;
    Proveedor proveedor;

    @BeforeEach
    void preparar() {
        service = new CompraService(repo, proveedores, catalogo, empresas, tiposCambio, contexto, new PoliticaCompras(), eventos, RELOJ);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(contexto.empresaId()).thenReturn(10L);
        when(empresas.margenVenta(10L)).thenReturn(new BigDecimal("40"));
        proveedor = conId(Proveedor.registrar(DocumentoIdentidad.de(TipoDocumento.RUC, "20100070970"),
                new DatosTercero("Distribuidora SAC", null, null, null)), 3L);
        when(proveedores.obtener(3L)).thenReturn(proveedor);
        when(catalogo.resumenes(anyCollection())).thenReturn(Map.of(
                9L, new ProductoResumen(9L, "GAS-500", "Gaseosa", "NIU", AfectacionIgv.GRAVADO, true, null, null, true, null, null, null),
                8L, new ProductoResumen(8L, "VIEJO", "Viejo", "NIU", AfectacionIgv.GRAVADO, true, null, null, false, null, null, null)));
        when(repo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 50L));
    }

    static CompraService.NuevaCompra nueva(Moneda moneda, LocalDate fecha, CompraService.LineaPedida... lineas) {
        return new CompraService.NuevaCompra(3L, TipoComprobanteCompra.FACTURA, "F001", 1, fecha, 1L, moneda, null, List.of(lineas), null, null, null);
    }

    static CompraService.LineaPedida linea(long producto, String precio, String venta) {
        return new CompraService.LineaPedida(producto, BigDecimal.TEN, new BigDecimal(precio), venta == null ? null : new BigDecimal(venta));
    }

    @Test
    void registrarFijaElPrecioYPublicaElIngreso() {
        ComprobanteCompra c = service.registrar(nueva(null, DIA, linea(9L, "5.90", null)));
        assertThat(c.getProveedorNombre()).isEqualTo("Distribuidora SAC");
        assertThat(c.getProveedorDocumento()).isEqualTo("20100070970");
        verify(catalogo).fijarPrecioVenta(9L, new BigDecimal("8.26"));
        verify(eventos).publishEvent(argThat((Object e) -> e instanceof CompraRegistrada r && r.compraId() == 50L && r.entradas().size() == 1));
    }

    @Test
    void enDolaresUsaElTipoDeCambioDelDia() {
        assertThatThrownBy(() -> service.registrar(nueva(Moneda.DOLARES, DIA, linea(9L, "1.18", null))))
                .hasMessageContaining("tipo de cambio del 02/12/2026");
        when(tiposCambio.delDia(DIA)).thenReturn(Optional.of(TipoCambio.registrar(DIA, new BigDecimal("3.79"), new BigDecimal("3.8"), DIA)));
        ComprobanteCompra c = service.registrar(nueva(Moneda.DOLARES, DIA, linea(9L, "1.18", null)));
        assertThat(c.getTipoCambio()).isEqualByComparingTo("3.8");
    }

    @Test
    void validaProveedorProductosYDuplicados() {
        assertThatThrownBy(() -> service.registrar(nueva(null, LocalDate.of(2026, 12, 27), linea(9L, "1", null))))
                .hasMessageContaining("futura");
        assertThatThrownBy(() -> service.registrar(new CompraService.NuevaCompra(null, TipoComprobanteCompra.FACTURA, "F001", 1, DIA, 1L,
                null, null, List.of(linea(9L, "1", null)), null, null, null))).hasMessageContaining("proveedor");
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA))).hasMessageContaining("al menos");
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, linea(8L, "1", null)))).hasMessageContaining("inactivo");
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, linea(7L, "1", null)))).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, new CompraService.LineaPedida(null, BigDecimal.ONE, BigDecimal.ONE, null))))
                .hasMessageContaining("elige el producto");
        when(repo.existsByProveedorIdAndTipoAndSerieAndNumero(eq(3L), any(), eq("F001"), anyInt())).thenReturn(true);
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, linea(9L, "1", null)))).isInstanceOf(ConflictoException.class);
        proveedor.desactivar();
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, linea(9L, "1", null)))).hasMessageContaining("proveedor está inactivo");
        verify(eventos, never()).publishEvent(any(Object.class));
    }

    @Test
    void anularPublicaLaAnulacion() {
        ComprobanteCompra c = conId(ComprobanteCompra.registrar(
                new pe.facturacion.compras.dominio.CabeceraCompra(3L, "x", "x", TipoComprobanteCompra.FACTURA, "F001", 1, DIA, 1L, null, null, null, pe.facturacion.common.dominio.TipoDocumento.RUC, null, null),
                List.of(new pe.facturacion.compras.dominio.LineaNueva(9L, "G", "G", AfectacionIgv.GRAVADO, true, BigDecimal.ONE, BigDecimal.ONE, null)),
                BigDecimal.TEN), 50L);
        when(repo.findById(50L)).thenReturn(Optional.of(c));
        service.anular(50L, null, "Error");
        assertThat(c.getEstado()).isEqualTo(EstadoCompra.ANULADA);
        verify(eventos).publishEvent(new CompraAnulada(50L));
        assertThat(service.obtener(50L).getLineas()).hasSize(1);
        assertThatThrownBy(() -> service.obtener(51L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void parametrosListadoYPermisos() {
        assertThat(service.parametros().margenVenta()).isEqualByComparingTo("40");
        assertThat(service.parametros().tasaIgv()).isEqualByComparingTo("0.18");
        when(repo.buscar(any(), any(), any(), any(), any())).thenReturn(Page.empty());
        assertThat(service.listar("f001", null, null, null, Pageable.unpaged())).isEmpty();
        verify(repo).buscar(eq("%f001%"), any(), any(), any(), any());
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(service::parametros).isInstanceOf(PermisoDenegadoException.class);
        assertThatThrownBy(() -> service.registrar(nueva(null, DIA, linea(9L, "1", null)))).isInstanceOf(PermisoDenegadoException.class);
    }
}
