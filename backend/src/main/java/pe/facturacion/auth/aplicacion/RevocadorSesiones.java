package pe.facturacion.auth.aplicacion;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.facturacion.auth.infra.RefreshTokenRepository;
import pe.facturacion.usuario.dominio.CredencialesRevocadas;

/**
 * Observer del evento {@link CredencialesRevocadas}: cierra todas las sesiones del usuario.
 * Es síncrono y corre en la transacción de quien publica: si falla, no se guarda el cambio del usuario.
 */
@Component
public class RevocadorSesiones {

    private final RefreshTokenRepository refreshTokens;

    public RevocadorSesiones(RefreshTokenRepository refreshTokens) {
        this.refreshTokens = refreshTokens;
    }

    @EventListener
    public void alRevocarCredenciales(CredencialesRevocadas evento) {
        refreshTokens.revocarTodos(evento.usuarioId());
    }
}
