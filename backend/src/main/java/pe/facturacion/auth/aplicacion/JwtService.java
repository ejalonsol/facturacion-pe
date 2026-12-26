package pe.facturacion.auth.aplicacion;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.usuario.dominio.Usuario;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/** Emite y valida los access tokens (JWT HS256 de vida corta). */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final Duration vida;
    private final Clock clock;

    public JwtService(AppProperties props, Clock clock) {
        String secret = props.jwt().secret();
        byte[] bytes;
        if (secret == null || secret.length() < 32) {
            log.warn("app.jwt.secret vacío o de menos de 32 caracteres: se genera uno aleatorio. "
                    + "Las sesiones se cerrarán cada vez que se reinicie el servidor.");
            bytes = new byte[48];
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.vida = Duration.ofMinutes(props.jwt().accessMinutes());
        this.clock = clock;
    }

    public String emitir(Usuario u) {
        Instant ahora = clock.instant();
        return Jwts.builder()
                .subject(String.valueOf(u.getId()))
                .claim("email", u.getEmail())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(vida)))
                .signWith(key)
                .compact();
    }

    public long segundosDeVida() {
        return vida.toSeconds();
    }

    /** Id del usuario si el token es válido y no ha caducado. */
    public Optional<Long> validar(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(key).clock(() -> Date.from(clock.instant()))
                    .build().parseSignedClaims(token).getPayload();
            return Optional.of(Long.parseLong(c.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
