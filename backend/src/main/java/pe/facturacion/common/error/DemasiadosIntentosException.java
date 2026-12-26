package pe.facturacion.common.error;

/** Demasiados intentos seguidos (429). */
public class DemasiadosIntentosException extends ExcepcionDeDominio {
    public DemasiadosIntentosException(String mensaje) {
        super(mensaje);
    }
}
