package pe.csjp.transcriptor.entity.enums;

/** Estado de una versión del acta. */
public enum EstadoActa implements ConEtiqueta {

    BORRADOR("Borrador"),
    VALIDADA("Validada");

    private final String etiqueta;

    EstadoActa(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
