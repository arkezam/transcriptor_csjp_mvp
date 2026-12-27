package pe.csjp.transcriptor.exception;

/** Datos que no cumplen las reglas (400). */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
