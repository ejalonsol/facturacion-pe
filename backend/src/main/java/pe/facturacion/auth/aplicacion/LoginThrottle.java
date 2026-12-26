package pe.facturacion.auth.aplicacion;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Bloquea temporalmente un email tras varios intentos fallidos de inicio de sesión. */
@Component
public class LoginThrottle {

    static final int MAX_INTENTOS = 5;
    static final Duration BLOQUEO = Duration.ofMinutes(5);

    private record Estado(int fallos, Instant hasta) {}

    private final Map<String, Estado> estados = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Segundos que faltan de bloqueo, o 0 si puede intentar. */
    public long segundosBloqueado(String email) {
        Estado e = estados.get(clave(email));
        if (e == null || e.hasta() == null) return 0;
        long s = Duration.between(clock.instant(), e.hasta()).toSeconds();
        if (s <= 0) {
            estados.remove(clave(email));
            return 0;
        }
        return s;
    }

    public void fallo(String email) {
        estados.compute(clave(email), (k, e) -> {
            int fallos = (e == null ? 0 : e.fallos()) + 1;
            return fallos >= MAX_INTENTOS ? new Estado(0, clock.instant().plus(BLOQUEO)) : new Estado(fallos, null);
        });
    }

    public void exito(String email) {
        estados.remove(clave(email));
    }

    private static String clave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
