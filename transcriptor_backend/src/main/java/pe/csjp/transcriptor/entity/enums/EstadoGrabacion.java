package pe.csjp.transcriptor.entity.enums;

/** Video recibido y su conversión a audio en el servidor. */
public enum EstadoGrabacion implements ConEtiqueta {

    RECIBIDA("Recibida"),
    PROCESANDO("Convirtiendo"),
    ALMACENADA("Almacenada"),
    ERROR("Con error");

    private final String etiqueta;

    EstadoGrabacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
