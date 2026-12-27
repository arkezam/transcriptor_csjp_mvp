package pe.csjp.transcriptor.exception;

/** Recurso inexistente (404). */
public class NoEncontradoException extends RuntimeException {

    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
