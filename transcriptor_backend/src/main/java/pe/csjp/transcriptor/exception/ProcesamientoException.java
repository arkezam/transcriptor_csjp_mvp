package pe.csjp.transcriptor.exception;

import lombok.Getter;

/** Falla al convertir o almacenar. reintentable=false: no tiene sentido volver a intentarlo. */
@Getter
public class ProcesamientoException extends RuntimeException {

    private final boolean reintentable;

    public ProcesamientoException(String mensaje, boolean reintentable) {
        super(mensaje);
        this.reintentable = reintentable;
    }

    public ProcesamientoException(String mensaje, Throwable causa, boolean reintentable) {
        super(mensaje, causa);
        this.reintentable = reintentable;
    }
}
