package pe.facturacion.auth;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.facturacion.common.AppProperties;
import pe.facturacion.usuario.Usuario;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static AppProperties props(String secret) {
        return new AppProperties(new AppProperties.Jwt(secret, 15, 7), new AppProperties.Cookie(false), null);
    }

    private static Usuario usuario(long id) {
        Usuario u = new Usuario();
        ReflectionTestUtils.setField(u, "id", id);
        u.setEmail("ana@test.pe");
        return u;
    }

    @Test
    void emiteYValida() {
        JwtService jwt = new JwtService(props("una-clave-secreta-de-al-menos-32-caracteres"));
        String token = jwt.emitir(usuario(42));
        assertThat(jwt.validar(token)).contains(42L);
        assertThat(jwt.segundosDeVida()).isEqualTo(900);
    }

    @Test
    void rechazaTokenDeOtraClaveOAlterado() {
        JwtService a = new JwtService(props("una-clave-secreta-de-al-menos-32-caracteres"));
        JwtService b = new JwtService(props("otra-clave-secreta-distinta-de-32-caracteres"));
        String token = a.emitir(usuario(1));
        assertThat(b.validar(token)).isEmpty();
        assertThat(a.validar(token + "x")).isEmpty();
        assertThat(a.validar("basura")).isEmpty();
    }

    @Test
    void sinSecretoGeneraUnoAleatorio() {
        JwtService jwt = new JwtService(props(""));
        assertThat(jwt.validar(jwt.emitir(usuario(7)))).contains(7L);
    }
}
