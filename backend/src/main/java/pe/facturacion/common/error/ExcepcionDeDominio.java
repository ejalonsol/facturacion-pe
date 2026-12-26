package pe.facturacion.common.error;

/**
 * Base de los errores de negocio. El dominio y la aplicación no conocen HTTP:
 * es {@code GlobalExceptionHandler} quien traduce cada tipo a su código de respuesta.
 */
public abstract class ExcepcionDeDominio extends RuntimeException {

    protected ExcepcionDeDominio(String mensaje) {
        super(mensaje);
    }
}
