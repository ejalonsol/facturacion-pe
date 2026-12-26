package pe.facturacion.auth.aplicacion;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.usuario.dominio.Usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-01-15T12:00:00Z"), ZoneOffset.UTC);

    private static AppProperties props(String secret) {
        return new AppProperties(new AppProperties.Jwt(secret, 15, 7), new AppProperties.Cookie(false), null);
    }

    private static Usuario usuario(long id) {
        Usuario u = Usuario.crear("Ana", "ana@test.pe", "hash", false);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void emiteYValida() {
        JwtService jwt = new JwtService(props("una-clave-secreta-de-al-menos-32-caracteres"), RELOJ);
        String token = jwt.emitir(usuario(42));
        assertThat(jwt.validar(token)).contains(42L);
        assertThat(jwt.segundosDeVida()).isEqualTo(900);
    }

    @Test
    void rechazaTokenDeOtraClaveOAlterado() {
        JwtService a = new JwtService(props("una-clave-secreta-de-al-menos-32-caracteres"), RELOJ);
        JwtService b = new JwtService(props("otra-clave-secreta-distinta-de-32-caracteres"), RELOJ);
        String token = a.emitir(usuario(1));
        assertThat(b.validar(token)).isEmpty();
        assertThat(a.validar(token + "x")).isEmpty();
        assertThat(a.validar("basura")).isEmpty();
    }

    @Test
    void rechazaTokenCaducado() {
        String secreto = "una-clave-secreta-de-al-menos-32-caracteres";
        String token = new JwtService(props(secreto), RELOJ).emitir(usuario(5));
        Clock dieciseisMinutosDespues = Clock.offset(RELOJ, Duration.ofMinutes(16));
        assertThat(new JwtService(props(secreto), dieciseisMinutosDespues).validar(token)).isEmpty();
    }

    @Test
    void sinSecretoGeneraUnoAleatorio() {
        JwtService jwt = new JwtService(props(""), RELOJ);
        assertThat(jwt.validar(jwt.emitir(usuario(7)))).contains(7L);
    }
}
