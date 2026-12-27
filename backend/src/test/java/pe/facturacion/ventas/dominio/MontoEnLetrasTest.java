package pe.facturacion.ventas.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.Moneda;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MontoEnLetrasTest {

    @Test
    void escribeElImporteComoEnElComprobante() {
        assertThat(MontoEnLetras.de(new BigDecimal("118.50"), Moneda.SOLES)).isEqualTo("CIENTO DIECIOCHO CON 50/100 SOLES");
        assertThat(MontoEnLetras.de(new BigDecimal("0.3"), Moneda.SOLES)).isEqualTo("CERO CON 30/100 SOLES");
        assertThat(MontoEnLetras.de(new BigDecimal("100"), Moneda.DOLARES)).isEqualTo("CIEN CON 00/100 DÓLARES AMERICANOS");
        assertThat(MontoEnLetras.de(new BigDecimal("21.005"), Moneda.SOLES)).isEqualTo("VEINTIUNO CON 01/100 SOLES");
    }

    @Test
    void numeros() {
        assertThat(MontoEnLetras.numero(16)).isEqualTo("DIECISÉIS");
        assertThat(MontoEnLetras.numero(45)).isEqualTo("CUARENTA Y CINCO");
        assertThat(MontoEnLetras.numero(30)).isEqualTo("TREINTA");
        assertThat(MontoEnLetras.numero(101)).isEqualTo("CIENTO UNO");
        assertThat(MontoEnLetras.numero(500)).isEqualTo("QUINIENTOS");
        assertThat(MontoEnLetras.numero(1000)).isEqualTo("MIL");
        assertThat(MontoEnLetras.numero(1001)).isEqualTo("MIL UNO");
        assertThat(MontoEnLetras.numero(21_000)).isEqualTo("VEINTIÚN MIL");
        assertThat(MontoEnLetras.numero(31_000)).isEqualTo("TREINTA Y UN MIL");
        assertThat(MontoEnLetras.numero(1_000_000)).isEqualTo("UN MILLÓN");
        assertThat(MontoEnLetras.numero(2_500_350)).isEqualTo("DOS MILLONES QUINIENTOS MIL TRESCIENTOS CINCUENTA");
        assertThat(MontoEnLetras.numero(21_000_000)).isEqualTo("VEINTIÚN MILLONES");
    }

    @Test
    void limite() {
        assertThatThrownBy(() -> MontoEnLetras.de(new BigDecimal("1000000000000"), Moneda.SOLES)).isInstanceOf(IllegalArgumentException.class);
    }
}
