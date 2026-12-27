package pe.facturacion.tesoreria.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.Moneda;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static pe.facturacion.tesoreria.dominio.Cuentas.CLIENTE;
import static pe.facturacion.tesoreria.dominio.Cuentas.DIA;
import static pe.facturacion.tesoreria.dominio.Cuentas.OTRO;
import static pe.facturacion.tesoreria.dominio.Cuentas.contado;
import static pe.facturacion.tesoreria.dominio.Cuentas.credito;
import static pe.facturacion.tesoreria.dominio.Cuentas.d;

class AntiguedadSaldosTest {

    @Test
    void repartePorTramosYAgrupaPorTerceroYMoneda() {
        Cuenta a = credito(1); // vence 100 el 1/12, 100 el 31/12 y 100 el 30/01
        a.aplicar(TipoOperacion.COBRO, 1L, DIA, d("40"));
        Cuenta b = contado(2, TipoCuenta.COBRAR, CLIENTE, Moneda.SOLES, "25"); // vence el 1/12
        Cuenta c = contado(3, TipoCuenta.COBRAR, OTRO, Moneda.SOLES, "10");
        Cuenta dolares = contado(4, TipoCuenta.COBRAR, CLIENTE, Moneda.DOLARES, "7");
        Cuenta pagada = contado(5, TipoCuenta.COBRAR, OTRO, Moneda.SOLES, "5");
        pagada.aplicar(TipoOperacion.COBRO, 2L, DIA, d("5"));

        // Corte el 15/01: la 1.ª cuota lleva 45 días vencida; la 2.ª, 15; la 3.ª está por vencer.
        var r = AntiguedadSaldos.calcular(List.of(a, b, c, dolares, pagada), DIA.plusDays(45));
        assertThat(r.corte()).isEqualTo(DIA.plusDays(45));
        assertThat(r.filas()).hasSize(3);
        var cliente = r.filas().get(0);
        assertThat(cliente.documento()).isEqualTo(CLIENTE.documento());
        assertThat(cliente.comprobantes()).isEqualTo(2);
        assertThat(cliente.diasMaximoVencido()).isEqualTo(45);
        assertThat(cliente.tramos().porVencer()).isEqualByComparingTo("100");
        assertThat(cliente.tramos().d1a30()).isEqualByComparingTo("100");
        assertThat(cliente.tramos().d31a60()).isEqualByComparingTo("85"); // 60 de la cuota + 25
        assertThat(cliente.tramos().vencido()).isEqualByComparingTo("185");
        assertThat(cliente.tramos().total()).isEqualByComparingTo("285");
        assertThat(r.filas().get(1).nombre()).isEqualTo(OTRO.nombre());
        assertThat(r.filas().get(2).moneda()).isEqualTo(Moneda.DOLARES);
        assertThat(r.totales().get(Moneda.SOLES).total()).isEqualByComparingTo("295");
        assertThat(r.totales().get(Moneda.DOLARES).d31a60()).isEqualByComparingTo("7");
    }

    @Test
    void tramosDe61A90YMasDe90() {
        Cuenta a = contado(1, TipoCuenta.PAGAR, OTRO, Moneda.SOLES, "10");
        assertThat(AntiguedadSaldos.calcular(List.of(a), DIA.plusDays(90)).filas().get(0).tramos().d61a90())
                .isEqualByComparingTo("10");
        assertThat(AntiguedadSaldos.calcular(List.of(a), DIA.plusDays(91)).filas().get(0).tramos().mas90())
                .isEqualByComparingTo("10");
        assertThat(AntiguedadSaldos.calcular(List.of(a), DIA).filas().get(0).tramos().porVencer())
                .isEqualByComparingTo("10");
        Cuenta varios = Cuenta.abrir(TipoCuenta.COBRAR, 1L, "03", "B001-1", new TerceroCuenta(null, null, null, "VARIOS"),
                Moneda.SOLES, DIA, d("3"), List.of(new Cuenta.Parte(DIA, d("3"))));
        assertThat(AntiguedadSaldos.calcular(List.of(varios), DIA).filas().get(0).documento()).isNull();
    }
}
