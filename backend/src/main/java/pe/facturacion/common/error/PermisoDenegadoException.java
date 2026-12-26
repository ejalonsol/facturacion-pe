package pe.facturacion.common.error;

/** El usuario está identificado pero no puede hacer esta acción (403). */
public class PermisoDenegadoException extends ExcepcionDeDominio {
    public PermisoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
