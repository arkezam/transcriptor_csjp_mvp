package pe.csjp.transcriptor.exception;

/** La operación choca con el estado actual (409): p. ej. un trabajo que ya no pertenece al worker. */
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
