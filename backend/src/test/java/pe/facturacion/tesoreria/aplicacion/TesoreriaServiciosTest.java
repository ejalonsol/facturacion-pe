package pe.facturacion.tesoreria.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.CompraPorPagar;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.Cuentas;
import pe.facturacion.tesoreria.dominio.EstadoCuenta;
import pe.facturacion.tesoreria.dominio.EstadoOperacion;
import pe.facturacion.tesoreria.dominio.OperacionTesoreria;
import pe.facturacion.tesoreria.dominio.TipoAbono;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.dominio.TipoOperacion;
import pe.facturacion.tesoreria.infra.CuentaRepository;
import pe.facturacion.tesoreria.infra.OperacionRepository;
import pe.facturacion.ventas.dominio.ComprobanteAnulado;
import pe.facturacion.ventas.dominio.CreditoAplicado;
import pe.facturacion.ventas.dominio.VentaPorCobrar;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.tesoreria.dominio.Cuentas.CLIENTE;
import static pe.facturacion.tesoreria.dominio.Cuentas.DIA;
import static pe.facturacion.tesoreria.dominio.Cuentas.EFECTIVO;
import static pe.facturacion.tesoreria.dominio.Cuentas.d;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TesoreriaServiciosTest {

    static final ZoneId LIMA = ZoneId.of("America/Lima");
    static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 12, 20, 10, 0, 0, 0, LIMA).toInstant(), LIMA);

    @Mock CuentaRepository cuentas;
    @Mock OperacionRepository operaciones;
    @Mock ContextoUsuario contexto;
    OperacionService service;
    CarteraService cartera;
    CuentasDeComprobantes listener;
    List<OperacionTesoreria> guardadas = new ArrayList<>();

    @BeforeEach
    void preparar() {
        PoliticaTesoreria politica = new PoliticaTesoreria();
        service = new OperacionService(operaciones, cuentas, contexto, politica, RELOJ);
        cartera = new CarteraService(cuentas, operaciones, contexto, politica, RELOJ);
        listener = new CuentasDeComprobantes(cuentas, service);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(contexto.empresaId()).thenReturn(10L);
        when(operaciones.save(any())).thenAnswer(i -> {
            OperacionTesoreria o = conId(i.getArgument(0), 70L + guardadas.size());
            guardadas.add(o);
            return o;
        });
        when(cuentas.save(any())).thenAnswer(i -> conId(i.getArgument(0), 5L));
    }

    @Test
    void registraUnCobroBloqueandoLasCuentas() {
        Cuenta a = Cuentas.credito(1);
        when(cuentas.paraActualizar(anyCollection())).thenReturn(List.of(a));
        OperacionTesoreria o = service.registrar(new OperacionService.NuevaOperacion(TipoOperacion.COBRO, DIA,
                new PagoInmediato(MedioPago.DEPOSITO, "123"), null, List.of(new OperacionService.Aplicacion(1L, d("80")))));
        assertThat(o.getId()).isEqualTo(70L);
        assertThat(a.saldo()).isEqualByComparingTo("220");

        when(operaciones.findById(70L)).thenReturn(Optional.of(o));
        service.anular(70L, null, "duplicado");
        assertThat(o.getEstado()).isEqualTo(EstadoOperacion.ANULADA);
        assertThat(a.saldo()).isEqualByComparingTo("300");
        assertThat(service.obtener(70L)).isSameAs(o);
    }

    @Test
    void validaElCobroAntesDeBloquear() {
        var una = List.of(new OperacionService.Aplicacion(1L, d("1")));
        assertThatThrownBy(() -> service.registrar(new OperacionService.NuevaOperacion(null, DIA, EFECTIVO, null, una)))
                .hasMessageContaining("cobro o un pago");
        assertThatThrownBy(() -> service.registrar(new OperacionService.NuevaOperacion(TipoOperacion.COBRO,
                LocalDate.of(2026, 12, 21), EFECTIVO, null, una))).hasMessageContaining("futura");
        assertThatThrownBy(() -> service.registrar(new OperacionService.NuevaOperacion(TipoOperacion.COBRO, DIA, EFECTIVO,
                null, List.of()))).hasMessageContaining("al menos");
        assertThatThrownBy(() -> service.registrar(new OperacionService.NuevaOperacion(TipoOperacion.COBRO, DIA, EFECTIVO,
                null, List.of(new OperacionService.Aplicacion(null, d("1")))))).hasMessageContaining("comprobante");
        when(cuentas.paraActualizar(anyCollection())).thenReturn(List.of());
        assertThatThrownBy(() -> service.registrar(new OperacionService.NuevaOperacion(TipoOperacion.COBRO, DIA, EFECTIVO,
                null, una))).isInstanceOf(NoEncontradoException.class);
        when(operaciones.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtener(9L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void permisosPorTipo() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        when(operaciones.buscar(any(), any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of()));
        assertThat(service.listar(TipoOperacion.COBRO, "ana", null, null, null, Pageable.unpaged())).isEmpty();
        assertThatThrownBy(() -> service.listar(TipoOperacion.PAGO, null, null, null, null, Pageable.unpaged()))
                .isInstanceOf(PermisoDenegadoException.class);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> cartera.antiguedad(TipoCuenta.COBRAR, null)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void consultasDeCartera() {
        Cuenta a = Cuentas.credito(1);
        when(cuentas.buscar(eq(TipoCuenta.COBRAR), isNull(), eq("20100070970"), isNull(), eq(Boolean.TRUE), any()))
                .thenReturn(new PageImpl<>(List.of(a)));
        assertThat(cartera.listar(TipoCuenta.COBRAR, null, " 20100070970 ", null, true, Pageable.unpaged())).containsExactly(a);
        when(cuentas.findById(1L)).thenReturn(Optional.of(a));
        when(operaciones.vigentesDeCuenta(1L)).thenReturn(List.of());
        assertThat(cartera.obtener(1L).cuenta()).isSameAs(a);
        when(cuentas.findById(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartera.obtener(2L)).isInstanceOf(NoEncontradoException.class);
        when(cuentas.pendientes(TipoCuenta.COBRAR, EstadoCuenta.VIGENTE)).thenReturn(List.of(a));
        assertThat(cartera.antiguedad(TipoCuenta.COBRAR, null).corte()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(cartera.antiguedad(TipoCuenta.COBRAR, DIA).filas()).hasSize(1);
        when(operaciones.totalesPorMoneda(TipoOperacion.COBRO, DIA, DIA))
                .thenReturn(List.<Object[]>of(new Object[]{Moneda.SOLES, d("10"), 2L}));
        assertThat(service.totales(TipoOperacion.COBRO, DIA, DIA)).containsExactly(new OperacionService.Total(Moneda.SOLES, d("10"), 2L));
    }

    @Test
    void unaVentaAlContadoCobradaAbreLaCuentaYElCobro() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        listener.alEmitir(new VentaPorCobrar(100L, "03", "B001-00000001", null, null, null, "CLIENTES VARIOS",
                Moneda.SOLES, DIA, d("50"), List.of(new VentaPorCobrar.Vencimiento(DIA, d("50"))), EFECTIVO));
        assertThat(guardadas).hasSize(1);
        OperacionTesoreria cobro = guardadas.get(0);
        assertThat(cobro.isInmediata()).isTrue();
        assertThat(cobro.getTotal()).isEqualByComparingTo("50");
        assertThat(cobro.getFecha()).isEqualTo(DIA);
    }

    @Test
    void unaCompraPagadaPorAlmacenSeRechaza() {
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        var compra = new CompraPorPagar(50L, "01", "F001-00000001", 3L, TipoDocumento.RUC, "20100070970", "Prov SAC",
                Moneda.SOLES, DIA, DIA.plusDays(30), d("118"), null);
        listener.alRegistrar(compra); // sin pago: Almacén puede registrar la compra
        assertThat(guardadas).isEmpty();
        var pagada = new CompraPorPagar(50L, "01", "F001-00000001", 3L, TipoDocumento.RUC, "20100070970", "Prov SAC",
                Moneda.SOLES, DIA, DIA, d("118"), EFECTIVO);
        assertThatThrownBy(() -> listener.alRegistrar(pagada)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void notasYAnulaciones() {
        Cuenta a = Cuentas.contado(1, TipoCuenta.COBRAR, CLIENTE, Moneda.SOLES, "100");
        when(cuentas.deOrigenParaActualizar(TipoCuenta.COBRAR, 10L)).thenReturn(Optional.of(a));
        listener.alAcreditar(new CreditoAplicado(900L, 10L, DIA, d("30")));
        assertThat(a.saldo()).isEqualByComparingTo("70");
        when(cuentas.deOrigenParaActualizar(TipoCuenta.COBRAR, 900L)).thenReturn(Optional.empty());
        when(cuentas.conAbono(TipoAbono.NOTA_CREDITO, 900L)).thenReturn(List.of(a));
        listener.alAnular(new ComprobanteAnulado(900L));
        assertThat(a.saldo()).isEqualByComparingTo("100");
        when(cuentas.deOrigenParaActualizar(TipoCuenta.COBRAR, 11L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> listener.alAcreditar(new CreditoAplicado(901L, 11L, DIA, d("1"))))
                .isInstanceOf(IllegalStateException.class);

        // Anular el comprobante anula también su cobro al contado, pero no otro cobro.
        OperacionTesoreria inmediato = conId(OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                List.of(new OperacionTesoreria.Aplicar(a, d("60"))), true), 80L);
        inmediato.aplicar(List.of(new OperacionTesoreria.Aplicar(a, d("60"))));
        when(operaciones.vigentesDeCuenta(1L)).thenReturn(List.of(inmediato));
        when(cuentas.conAbono(TipoAbono.NOTA_CREDITO, 10L)).thenReturn(List.of());
        listener.alAnular(new ComprobanteAnulado(10L));
        assertThat(inmediato.getEstado()).isEqualTo(EstadoOperacion.ANULADA);
        assertThat(a.getEstado()).isEqualTo(EstadoCuenta.ANULADA);

        Cuenta p = Cuentas.contado(2, TipoCuenta.PAGAR, CLIENTE, Moneda.SOLES, "40");
        OperacionTesoreria otro = conId(OperacionTesoreria.registrar(TipoOperacion.PAGO, DIA, EFECTIVO, null,
                List.of(new OperacionTesoreria.Aplicar(p, d("40"))), false), 81L);
        otro.aplicar(List.of(new OperacionTesoreria.Aplicar(p, d("40"))));
        when(cuentas.deOrigenParaActualizar(TipoCuenta.PAGAR, 20L)).thenReturn(Optional.of(p));
        when(operaciones.vigentesDeCuenta(2L)).thenReturn(List.of(otro));
        assertThatThrownBy(() -> listener.alAnular(new CompraAnulada(20L))).hasMessageContaining("pagos vigentes");
        assertThat(otro.getEstado()).isEqualTo(EstadoOperacion.VIGENTE);
    }

    @Test
    void unaCompraAlCreditoAbreSuCuentaConVencimiento() {
        listener.alRegistrar(new CompraPorPagar(50L, "01", "F001-00000001", 3L, TipoDocumento.RUC, "20100070970",
                "Prov SAC", Moneda.DOLARES, DIA, DIA.plusDays(30), new BigDecimal("118.00"), null));
        org.mockito.Mockito.verify(cuentas).save(org.mockito.ArgumentMatchers.argThat(c ->
                c.getTipo() == TipoCuenta.PAGAR && c.proximoVencimiento().equals(DIA.plusDays(30))
                        && c.getMoneda() == Moneda.DOLARES));
    }
}
