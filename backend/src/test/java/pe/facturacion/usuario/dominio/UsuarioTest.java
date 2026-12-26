package pe.facturacion.usuario.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.Rol;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsuarioTest {

    @Test
    void elAltaObligaACambiarLaClaveYNormalizaElEmail() {
        Usuario u = Usuario.crear(" Ana ", " Ana@Test.PE ", "hash", false);
        assertThat(u.getNombre()).isEqualTo("Ana");
        assertThat(u.getEmail()).isEqualTo("ana@test.pe");
        assertThat(u.isDebeCambiarClave()).isTrue();
        assertThat(u.isActivo()).isTrue();
        assertThat(u.isSuperadmin()).isFalse();
    }

    @Test
    void cambiarLaClavePropiaQuitaLaObligacionYRestablecerlaLaPone() {
        Usuario u = Usuario.crear("Ana", "ana@test.pe", "h1", false);
        u.cambiarClave("h2");
        assertThat(u.isDebeCambiarClave()).isFalse();
        assertThat(u.getPasswordHash()).isEqualTo("h2");
        u.restablecerClave("h3");
        assertThat(u.isDebeCambiarClave()).isTrue();
        assertThat(u.getPasswordHash()).isEqualTo("h3");
    }

    @Test
    void estadoPermisosYAcceso() {
        Usuario u = Usuario.crear("Ana", "ana@test.pe", "h", false);
        u.desactivar();
        u.definirSuperadmin(true);
        LocalDateTime t = LocalDateTime.of(2026, 1, 15, 9, 0);
        u.registrarAcceso(t);
        assertThat(u.isActivo()).isFalse();
        assertThat(u.isSuperadmin()).isTrue();
        assertThat(u.getUltimoAcceso()).isEqualTo(t);
        u.activar();
        assertThat(u.isActivo()).isTrue();
    }

    @Test
    void validaDatosYClave() {
        assertThatThrownBy(() -> Usuario.crear(" ", "a@a.pe", "h", false)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Usuario.normalizarEmail(null)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Usuario.validarClave("corta")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Usuario.validarClave(null)).isInstanceOf(ReglaNegocioException.class);
        assertThatCode(() -> Usuario.validarClave("larga123")).doesNotThrowAnyException();
    }

    @Test
    void accesoAEmpresa() {
        Usuario u = Usuario.crear("Ana", "ana@test.pe", "h", false);
        UsuarioEmpresa ue = new UsuarioEmpresa(u, 10L, Rol.VENDEDOR);
        ue.cambiarRol(Rol.ADMIN);
        assertThat(ue.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(ue.getEmpresaId()).isEqualTo(10L);
        assertThat(ue.getUsuario()).isSameAs(u);
    }
}
