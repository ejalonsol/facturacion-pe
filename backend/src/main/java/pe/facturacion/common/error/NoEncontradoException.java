package pe.facturacion.common.error;

/** El recurso no existe o no es visible para quien lo pide (404). */
public class NoEncontradoException extends ExcepcionDeDominio {
    public NoEncontradoException(String que) {
        super(que + " no encontrado");
    }
}
