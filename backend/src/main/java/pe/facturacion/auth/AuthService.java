package pe.facturacion.auth;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.auth.AuthDtos.EmpresaAcceso;
import pe.facturacion.auth.AuthDtos.Sesion;
import pe.facturacion.auth.AuthDtos.UsuarioSesion;
import pe.facturacion.common.ApiException;
import pe.facturacion.common.AppProperties;
import pe.facturacion.empresa.EmpresaRepository;
import pe.facturacion.usuario.Rol;
import pe.facturacion.usuario.Usuario;
import pe.facturacion.usuario.UsuarioEmpresaRepository;
import pe.facturacion.usuario.UsuarioRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Service
public class AuthService {

    /** Resultado de iniciar o renovar sesión: la sesión para el cliente y el refresh token para la cookie. */
    public record Emision(Sesion sesion, String refreshToken) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final UsuarioEmpresaRepository accesos;
    private final EmpresaRepository empresas;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginThrottle throttle;
    private final AppProperties props;

    public AuthService(UsuarioRepository usuarios, UsuarioEmpresaRepository accesos, EmpresaRepository empresas,
                       RefreshTokenRepository refreshTokens, PasswordEncoder encoder, JwtService jwt,
                       LoginThrottle throttle, AppProperties props) {
        this.usuarios = usuarios;
        this.accesos = accesos;
        this.empresas = empresas;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.throttle = throttle;
        this.props = props;
    }

    @Transactional
    public Emision login(String email, String password) {
        long espera = throttle.segundosBloqueado(email);
        if (espera > 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos. Vuelve a intentarlo en " + Math.max(1, espera / 60) + " min.");
        }
        Usuario u = usuarios.findByEmailIgnoreCase(email.trim())
                .filter(x -> encoder.matches(password, x.getPasswordHash()))
                .orElse(null);
        if (u == null) {
            throttle.fallo(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        }
        if (!u.isActivo()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Tu usuario está desactivado");
        }
        throttle.exito(email);
        u.setUltimoAcceso(LocalDateTime.now());
        return emitir(u);
    }

    /**
     * Rota el refresh token: el usado queda revocado y se entrega uno nuevo.
     * Si llega un token ya revocado (posible robo), se revocan todas las sesiones del usuario.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Emision refresh(String token) {
        if (token == null || token.isBlank()) throw sinSesion();
        RefreshToken rt = refreshTokens.findByTokenHash(hash(token)).orElseThrow(AuthService::sinSesion);
        Usuario u = rt.getUsuario();
        if (rt.isRevocado()) {
            refreshTokens.revocarTodos(u.getId());
            throw sinSesion();
        }
        if (rt.getExpiraEn().isBefore(LocalDateTime.now()) || !u.isActivo()) {
            rt.setRevocado(true);
            throw sinSesion();
        }
        rt.setRevocado(true);
        return emitir(u);
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) return;
        refreshTokens.findByTokenHash(hash(token)).ifPresent(rt -> rt.setRevocado(true));
    }

    @Transactional(readOnly = true)
    public Sesion sesionActual() {
        Usuario u = usuarios.findById(Current.user().id()).orElseThrow(AuthService::sinSesion);
        return new Sesion(null, 0, usuarioSesion(u), empresasDe(u));
    }

    @Transactional
    public void cambiarClave(String actual, String nueva) {
        Usuario u = usuarios.findById(Current.user().id()).orElseThrow(AuthService::sinSesion);
        if (!encoder.matches(actual, u.getPasswordHash())) {
            throw ApiException.invalido("La contraseña actual no es correcta");
        }
        if (encoder.matches(nueva, u.getPasswordHash())) {
            throw ApiException.invalido("La nueva contraseña debe ser distinta de la actual");
        }
        u.setPasswordHash(encoder.encode(nueva));
        u.setDebeCambiarClave(false);
    }

    /** Empresas a las que el usuario puede entrar; el superadministrador ve todas las activas como ADMIN. */
    public List<EmpresaAcceso> empresasDe(Usuario u) {
        if (u.isSuperadmin()) {
            return empresas.findByActivoTrueOrderByRazonSocial().stream()
                    .map(e -> new EmpresaAcceso(e.getId(), e.getRuc(), e.getRazonSocial(), e.getNombreComercial(), Rol.ADMIN))
                    .toList();
        }
        return accesos.findByUsuarioId(u.getId()).stream()
                .filter(ue -> ue.getEmpresa().isActivo())
                .map(ue -> new EmpresaAcceso(ue.getEmpresa().getId(), ue.getEmpresa().getRuc(),
                        ue.getEmpresa().getRazonSocial(), ue.getEmpresa().getNombreComercial(), ue.getRol()))
                .toList();
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void limpiarExpirados() {
        refreshTokens.borrarExpirados(LocalDateTime.now().minusDays(1));
    }

    private Emision emitir(Usuario u) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(u, hash(refresh),
                LocalDateTime.now().plusDays(props.jwt().refreshDays())));
        Sesion s = new Sesion(jwt.emitir(u), jwt.segundosDeVida(), usuarioSesion(u), empresasDe(u));
        return new Emision(s, refresh);
    }

    private static UsuarioSesion usuarioSesion(Usuario u) {
        return new UsuarioSesion(u.getId(), u.getNombre(), u.getEmail(), u.isSuperadmin(), u.isDebeCambiarClave());
    }

    private static ApiException sinSesion() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "La sesión ha caducado. Vuelve a iniciar sesión.");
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
