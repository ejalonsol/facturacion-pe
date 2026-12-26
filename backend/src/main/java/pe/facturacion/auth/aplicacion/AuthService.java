package pe.facturacion.auth.aplicacion;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.auth.aplicacion.ModelosSesion.EmpresaAcceso;
import pe.facturacion.auth.aplicacion.ModelosSesion.Emision;
import pe.facturacion.auth.aplicacion.ModelosSesion.Sesion;
import pe.facturacion.auth.aplicacion.ModelosSesion.UsuarioSesion;
import pe.facturacion.auth.dominio.RefreshToken;
import pe.facturacion.auth.infra.RefreshTokenRepository;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.common.error.DemasiadosIntentosException;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.usuario.aplicacion.CuentaService;
import pe.facturacion.usuario.dominio.Usuario;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/** Inicio, renovación y cierre de sesión. Los datos de la cuenta los da {@link CuentaService}. */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CuentaService cuentas;
    private final RefreshTokenRepository refreshTokens;
    private final JwtService jwt;
    private final LoginThrottle throttle;
    private final ContextoUsuario contexto;
    private final AppProperties props;
    private final Clock clock;

    public AuthService(CuentaService cuentas, RefreshTokenRepository refreshTokens, JwtService jwt,
                       LoginThrottle throttle, ContextoUsuario contexto, AppProperties props, Clock clock) {
        this.cuentas = cuentas;
        this.refreshTokens = refreshTokens;
        this.jwt = jwt;
        this.throttle = throttle;
        this.contexto = contexto;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public Emision login(String email, String password) {
        long espera = throttle.segundosBloqueado(email);
        if (espera > 0) {
            throw new DemasiadosIntentosException(
                    "Demasiados intentos. Vuelve a intentarlo en " + Math.max(1, espera / 60) + " min.");
        }
        Usuario u = cuentas.verificarCredenciales(email, password).orElse(null);
        if (u == null) {
            throttle.fallo(email);
            throw new NoAutenticadoException("Email o contraseña incorrectos");
        }
        if (!u.isActivo()) throw new PermisoDenegadoException("Tu usuario está desactivado");
        throttle.exito(email);
        cuentas.registrarAcceso(u.getId());
        return emitir(u);
    }

    /**
     * Rota el refresh token: el usado queda revocado y se entrega uno nuevo.
     * Si llega un token ya revocado (posible robo), se revocan todas las sesiones del usuario.
     */
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public Emision refresh(String token) {
        if (token == null || token.isBlank()) throw sinSesion();
        RefreshToken rt = refreshTokens.findByTokenHash(hash(token)).orElseThrow(AuthService::sinSesion);
        Usuario u = rt.getUsuario();
        if (rt.isRevocado()) {
            refreshTokens.revocarTodos(u.getId());
            throw sinSesion();
        }
        rt.revocar();
        if (rt.caducado(ahora()) || !u.isActivo()) throw sinSesion();
        return emitir(u);
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) return;
        refreshTokens.findByTokenHash(hash(token)).ifPresent(RefreshToken::revocar);
    }

    @Transactional(readOnly = true)
    public Sesion sesionActual() {
        Usuario u = cuentas.activo(contexto.usuario().id()).orElseThrow(AuthService::sinSesion);
        return new Sesion(null, 0, usuarioSesion(u), empresasDe(u));
    }

    @Transactional
    public void cambiarClave(String actual, String nueva) {
        cuentas.cambiarClave(contexto.usuario().id(), actual, nueva);
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void limpiarExpirados() {
        refreshTokens.borrarExpirados(ahora().minusDays(1));
    }

    private Emision emitir(Usuario u) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime ahora = ahora();
        refreshTokens.save(new RefreshToken(u, hash(refresh), ahora, ahora.plusDays(props.jwt().refreshDays())));
        Sesion s = new Sesion(jwt.emitir(u), jwt.segundosDeVida(), usuarioSesion(u), empresasDe(u));
        return new Emision(s, refresh);
    }

    private List<EmpresaAcceso> empresasDe(Usuario u) {
        return cuentas.empresasDisponibles(u).stream()
                .map(a -> new EmpresaAcceso(a.empresaId(), a.ruc(), a.razonSocial(), a.nombreComercial(), a.rol()))
                .toList();
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }

    private static UsuarioSesion usuarioSesion(Usuario u) {
        return new UsuarioSesion(u.getId(), u.getNombre(), u.getEmail(), u.isSuperadmin(), u.isDebeCambiarClave());
    }

    private static NoAutenticadoException sinSesion() {
        return new NoAutenticadoException("La sesión ha caducado. Vuelve a iniciar sesión.");
    }

    static String hash(String valor) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
