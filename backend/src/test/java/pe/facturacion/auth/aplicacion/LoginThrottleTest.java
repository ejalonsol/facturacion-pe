package pe.facturacion.auth.aplicacion;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {

    /** Reloj que la prueba puede adelantar. */
    private static final class RelojManual extends Clock {
        private final AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-01-15T12:00:00Z"));
        void avanzar(Duration d) { ahora.updateAndGet(i -> i.plus(d)); }
        @Override public Instant instant() { return ahora.get(); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    @Test
    void bloqueaTrasCincoFallosYSeLiberaConExito() {
        LoginThrottle t = new LoginThrottle(new RelojManual());
        for (int i = 0; i < LoginThrottle.MAX_INTENTOS - 1; i++) t.fallo("Ana@Test.pe");
        assertThat(t.segundosBloqueado("ana@test.pe")).isZero();

        t.fallo("ana@test.pe");
        assertThat(t.segundosBloqueado("ANA@test.pe")).isPositive();
        assertThat(t.segundosBloqueado("otro@test.pe")).isZero();

        t.exito("ana@test.pe");
        assertThat(t.segundosBloqueado("ana@test.pe")).isZero();
    }

    @Test
    void elBloqueoCaducaSolo() {
        RelojManual reloj = new RelojManual();
        LoginThrottle t = new LoginThrottle(reloj);
        for (int i = 0; i < LoginThrottle.MAX_INTENTOS; i++) t.fallo("ana@test.pe");
        assertThat(t.segundosBloqueado("ana@test.pe")).isEqualTo(LoginThrottle.BLOQUEO.toSeconds());

        reloj.avanzar(LoginThrottle.BLOQUEO.plusSeconds(1));
        assertThat(t.segundosBloqueado("ana@test.pe")).isZero();
    }
}
