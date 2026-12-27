package pe.facturacion.tesoreria.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.Moneda;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.tesoreria.dominio.Cuentas.CLIENTE;
import static pe.facturacion.tesoreria.dominio.Cuentas.DIA;
import static pe.facturacion.tesoreria.dominio.Cuentas.OTRO;
import static pe.facturacion.tesoreria.dominio.Cuentas.credito;
import static pe.facturacion.tesoreria.dominio.Cuentas.d;

class CuentaTest {

    @Test
    void abreConVencimientosOrdenadosQueSumanElImporte() {
        Cuenta c = credito(1);
        assertThat(c.getVencimientos()).extracting(Vencimiento::getFecha)
                .containsExactly(DIA, DIA.plusDays(30), DIA.plusDays(60));
        assertThat(c.getVencimientos()).extracting(Vencimiento::getNumero).containsExactly(1, 2, 3);
        assertThat(c.saldo()).isEqualByComparingTo("300");
        assertThat(c.pendiente()).isTrue();
        assertThat(c.getEstado()).isEqualTo(EstadoCuenta.VIGENTE);
        assertThat(c.tercero()).isEqualTo(CLIENTE);
        assertThat(c.getTerceroTipoDocumento()).isEqualTo(CLIENTE.tipoDocumento());
        assertThat(c.getOrigenId()).isEqualTo(10L);
        assertThat(c.getTipoComprobante()).isEqualTo("01");
        assertThat(c.proximoVencimiento()).isEqualTo(DIA);
    }

    @Test
    void rechazaCuentasMalFormadas() {
        var parte = List.of(new Cuenta.Parte(DIA, d("10")));
        assertThatThrownBy(() -> Cuenta.abrir(TipoCuenta.COBRAR, 1L, "01", "F", CLIENTE, Moneda.SOLES, DIA, d("0"), parte))
                .hasMessageContaining("importe");
        assertThatThrownBy(() -> Cuenta.abrir(TipoCuenta.COBRAR, 1L, "01", "F", CLIENTE, Moneda.SOLES, DIA, d("10"), List.of()))
                .hasMessageContaining("vencimientos");
        assertThatThrownBy(() -> Cuenta.abrir(TipoCuenta.COBRAR, 1L, "01", "F", CLIENTE, Moneda.SOLES, DIA, d("11"), parte))
                .hasMessageContaining("suman 10");
        assertThatThrownBy(() -> Cuenta.abrir(TipoCuenta.COBRAR, 1L, "01", "F", CLIENTE, Moneda.SOLES, DIA.plusDays(1), d("10"), parte))
                .hasMessageContaining("anterior a la emisión");
        assertThatThrownBy(() -> new TerceroCuenta(1L, null, null, " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void losAbonosCubrenPrimeroElVencimientoMasAntiguo() {
        Cuenta c = credito(1);
        c.aplicar(TipoOperacion.COBRO, 50L, DIA.plusDays(2), d("150.00"));
        assertThat(c.saldo()).isEqualByComparingTo("150");
        assertThat(c.pendientes()).extracting(Cuenta.Pendiente::pendiente)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(d("0"), d("50"), d("100"));
        assertThat(c.proximoVencimiento()).isEqualTo(DIA.plusDays(30));
        c.aplicar(TipoOperacion.COBRO, 51L, DIA.plusDays(3), d("150"));
        assertThat(c.pendiente()).isFalse();
        assertThat(c.proximoVencimiento()).isEqualTo(DIA.plusDays(60));
        assertThat(c.getAbonos()).extracting(Abono::getOrigenId).containsExactly(50L, 51L);
        assertThat(c.getAbonos().get(0).getTipo()).isEqualTo(TipoAbono.COBRO);
        assertThat(c.getAbonos().get(0).getFecha()).isEqualTo(DIA.plusDays(2));
    }

    @Test
    void unCobroNoPasaDelSaldoNiEsAnteriorALaEmision() {
        Cuenta c = credito(1);
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA, d("300.01"))).hasMessageContaining("saldo de PEN 300.00");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA.minusDays(1), d("1"))).hasMessageContaining("anterior a la emisión");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA, d("0"))).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA, null)).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA, d("1.005"))).hasMessageContaining("2 decimales");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.PAGO, 1L, DIA, d("1"))).hasMessageContaining("por cobrar: no admite un pago");
        Cuenta p = Cuentas.contado(2, TipoCuenta.PAGAR, OTRO, Moneda.SOLES, "10");
        assertThatThrownBy(() -> p.aplicar(TipoOperacion.COBRO, 1L, DIA, d("1"))).hasMessageContaining("por pagar: no admite un cobro");
        c.aplicar(TipoOperacion.COBRO, 1L, DIA, d("1.50"));
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 1L, DIA, d("1"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unaNotaDeCreditoPuedeDejarSaldoAFavorYSeRetira() {
        Cuenta c = Cuentas.contado(1, TipoCuenta.COBRAR, CLIENTE, Moneda.SOLES, "100");
        c.aplicar(TipoOperacion.COBRO, 7L, DIA, d("100"));
        c.acreditar(9L, DIA, d("30"));
        assertThat(c.saldo()).isEqualByComparingTo("-30");
        assertThat(c.pendiente()).isFalse();
        assertThat(c.pendientes().get(0).pendiente()).isEqualByComparingTo("0");
        c.retirar(TipoAbono.NOTA_CREDITO, 9L);
        c.retirar(TipoAbono.COBRO, 7L);
        assertThat(c.saldo()).isEqualByComparingTo("100");
        assertThatThrownBy(() -> c.retirar(TipoAbono.COBRO, 7L)).isInstanceOf(IllegalStateException.class);
        Cuenta p = Cuentas.contado(2, TipoCuenta.PAGAR, OTRO, Moneda.SOLES, "10");
        assertThatThrownBy(() -> p.acreditar(1L, DIA, d("1"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void seAnulaSoloSinCobrosNiPagos() {
        Cuenta c = credito(1);
        c.aplicar(TipoOperacion.COBRO, 7L, DIA, d("10"));
        assertThatThrownBy(c::anular).hasMessageContaining("tiene cobros vigentes");
        c.retirar(TipoAbono.COBRO, 7L);
        c.acreditar(9L, DIA, d("5")); // las notas las anula ventas antes que el comprobante
        c.anular();
        assertThat(c.getEstado()).isEqualTo(EstadoCuenta.ANULADA);
        assertThat(c.pendiente()).isFalse();
        assertThat(c.pendientes()).allMatch(p -> p.pendiente().signum() == 0);
        assertThatThrownBy(c::anular).hasMessageContaining("anulado");
        assertThatThrownBy(() -> c.aplicar(TipoOperacion.COBRO, 8L, DIA, d("1"))).hasMessageContaining("anulado");
        Cuenta p = Cuentas.contado(2, TipoCuenta.PAGAR, OTRO, Moneda.SOLES, "10");
        p.aplicar(TipoOperacion.PAGO, 3L, DIA, d("10"));
        assertThatThrownBy(p::anular).hasMessageContaining("tiene pagos vigentes");
    }

    @Test
    void elMismoTerceroEsElMismoDocumento() {
        assertThat(CLIENTE.mismoQue(new TerceroCuenta(99L, CLIENTE.tipoDocumento(), CLIENTE.documento(), "Otro nombre"))).isTrue();
        assertThat(CLIENTE.mismoQue(OTRO)).isFalse();
        TerceroCuenta varios = new TerceroCuenta(null, null, null, "CLIENTES VARIOS");
        assertThat(varios.mismoQue(varios)).isFalse();
        assertThat(TipoCuenta.COBRAR.operacion()).isEqualTo(TipoOperacion.COBRO);
        assertThat(TipoCuenta.PAGAR.operacion()).isEqualTo(TipoOperacion.PAGO);
        assertThat(TipoOperacion.PAGO.abono()).isEqualTo(TipoAbono.PAGO);
    }
}
