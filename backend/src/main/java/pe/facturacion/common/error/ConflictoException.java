package pe.facturacion.common.error;

/** La operación choca con el estado actual: duplicado o versión desactualizada (409). */
public class ConflictoException extends ExcepcionDeDominio {
    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
