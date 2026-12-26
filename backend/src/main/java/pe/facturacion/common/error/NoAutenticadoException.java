package pe.facturacion.common.error;

/** No hay sesión válida (401). */
public class NoAutenticadoException extends ExcepcionDeDominio {
    public NoAutenticadoException(String mensaje) {
        super(mensaje);
    }
}
