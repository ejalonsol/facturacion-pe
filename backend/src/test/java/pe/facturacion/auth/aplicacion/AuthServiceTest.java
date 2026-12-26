package pe.facturacion.auth.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.facturacion.auth.aplicacion.ModelosSesion.Emision;
import pe.facturacion.auth.dominio.RefreshToken;
import pe.facturacion.auth.infra.RefreshTokenRepository;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.common.error.DemasiadosIntentosException;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.usuario.aplicacion.AccesoDetalle;
import pe.facturacion.usuario.aplicacion.CuentaService;
import pe.facturacion.usuario.dominio.CredencialesRevocadas;
import pe.facturacion.usuario.dominio.Usuario;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-01-15T14:00:00Z"), ZoneOffset.UTC);
    static final LocalDateTime AHORA = LocalDateTime.of(2026, 1, 15, 14, 0);

    @Mock CuentaService cuentas;
    @Mock RefreshTokenRepository refreshTokens;
    @Mock ContextoUsuario contexto;
    LoginThrottle throttle;
    AuthService auth;
    Usuario ana;

    @BeforeEach
    void preparar() {
        AppProperties props = new AppProperties(new AppProperties.Jwt("clave-de-pruebas-de-al-menos-32-caracteres", 15, 7),
                new AppProperties.Cookie(false), null);
        throttle = new LoginThrottle(RELOJ);
        auth = new AuthService(cuentas, refreshTokens, new JwtService(props, RELOJ), throttle, contexto, props, RELOJ);
        ana = conId(Usuario.crear("Ana", "ana@test.pe", "h", false), 5L);
    }

    private RefreshToken token(String valor, LocalDateTime expira) {
        RefreshToken rt = new RefreshToken(ana, AuthService.hash(valor), AHORA.minusDays(1), expira);
        when(refreshTokens.findByTokenHash(AuthService.hash(valor))).thenReturn(Optional.of(rt));
        return rt;
    }

    @Test
    void loginCorrectoEmiteSesionYGuardaElRefreshComoHash() {
        when(cuentas.verificarCredenciales("ana@test.pe", "clave")).thenReturn(Optional.of(ana));
        when(cuentas.empresasDisponibles(ana)).thenReturn(List.of(
                new AccesoDetalle(10L, "20131312955", "Andina", null, true, Rol.VENDEDOR)));

        Emision e = auth.login("ana@test.pe", "clave");

        assertThat(e.sesion().accessToken()).isNotBlank();
        assertThat(e.sesion().empresas()).extracting(ModelosSesion.EmpresaAcceso::rol).containsExactly(Rol.VENDEDOR);
        ArgumentCaptor<RefreshToken> guardado = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(guardado.capture());
        assertThat(guardado.getValue().getTokenHash()).isEqualTo(AuthService.hash(e.refreshToken()))
                .isNotEqualTo(e.refreshToken());
        assertThat(guardado.getValue().getExpiraEn()).isEqualTo(AHORA.plusDays(7));
        verify(cuentas).registrarAcceso(5L);
    }

    @Test
    void loginFallidoCuentaParaElBloqueo() {
        when(cuentas.verificarCredenciales(any(), any())).thenReturn(Optional.empty());
        for (int i = 0; i < LoginThrottle.MAX_INTENTOS; i++) {
            assertThatThrownBy(() -> auth.login("ana@test.pe", "mala")).isInstanceOf(NoAutenticadoException.class);
        }
        assertThatThrownBy(() -> auth.login("ana@test.pe", "mala")).isInstanceOf(DemasiadosIntentosException.class);
    }

    @Test
    void usuarioDesactivadoNoEntra() {
        ana.desactivar();
        when(cuentas.verificarCredenciales("ana@test.pe", "clave")).thenReturn(Optional.of(ana));
        assertThatThrownBy(() -> auth.login("ana@test.pe", "clave")).isInstanceOf(PermisoDenegadoException.class);
        verify(cuentas, never()).registrarAcceso(any());
    }

    @Test
    void refreshRotaElToken() {
        RefreshToken viejo = token("viejo", AHORA.plusDays(3));
        Emision e = auth.refresh("viejo");
        assertThat(viejo.isRevocado()).isTrue();
        assertThat(e.refreshToken()).isNotEqualTo("viejo");
    }

    @Test
    void reutilizarUnTokenRevocadoCierraTodasLasSesiones() {
        token("robado", AHORA.plusDays(3)).revocar();
        assertThatThrownBy(() -> auth.refresh("robado")).isInstanceOf(NoAutenticadoException.class);
        verify(refreshTokens).revocarTodos(5L);
    }

    @Test
    void refreshCaducadoDesconocidoOVacio() {
        RefreshToken caducado = token("caducado", AHORA.minusMinutes(1));
        assertThatThrownBy(() -> auth.refresh("caducado")).isInstanceOf(NoAutenticadoException.class);
        assertThat(caducado.isRevocado()).isTrue();
        assertThatThrownBy(() -> auth.refresh(" ")).isInstanceOf(NoAutenticadoException.class);
        when(refreshTokens.findByTokenHash(AuthService.hash("otro"))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> auth.refresh("otro")).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void logoutRevocaElToken() {
        RefreshToken rt = token("activo", AHORA.plusDays(1));
        auth.logout("activo");
        auth.logout(null);
        assertThat(rt.isRevocado()).isTrue();
    }

    @Test
    void sesionActualYCambioDeClave() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        when(cuentas.activo(3L)).thenReturn(Optional.of(ana));
        assertThat(auth.sesionActual().usuario().email()).isEqualTo("ana@test.pe");
        assertThat(auth.sesionActual().accessToken()).isNull();

        auth.cambiarClave("a", "b");
        verify(cuentas).cambiarClave(3L, "a", "b");
    }

    @Test
    void limpiezaDiariaYRevocacionPorEvento() {
        auth.limpiarExpirados();
        verify(refreshTokens).borrarExpirados(AHORA.minusDays(1));

        new RevocadorSesiones(refreshTokens).alRevocarCredenciales(new CredencialesRevocadas(5L));
        verify(refreshTokens).revocarTodos(5L);
    }
}
