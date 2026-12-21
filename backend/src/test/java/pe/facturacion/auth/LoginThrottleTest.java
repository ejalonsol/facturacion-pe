package pe.facturacion.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {

    @Test
    void bloqueaTrasCincoFallosYSeLiberaConExito() {
        LoginThrottle t = new LoginThrottle();
        for (int i = 0; i < LoginThrottle.MAX_INTENTOS - 1; i++) t.fallo("Ana@Test.pe");
        assertThat(t.segundosBloqueado("ana@test.pe")).isZero();

        t.fallo("ana@test.pe");
        assertThat(t.segundosBloqueado("ANA@test.pe")).isPositive();
        assertThat(t.segundosBloqueado("otro@test.pe")).isZero();

        t.exito("ana@test.pe");
        assertThat(t.segundosBloqueado("ana@test.pe")).isZero();
    }
}
