package pe.facturacion.common.error;

/** Los datos no cumplen una regla de negocio (400). */
public class ReglaNegocioException extends ExcepcionDeDominio {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
