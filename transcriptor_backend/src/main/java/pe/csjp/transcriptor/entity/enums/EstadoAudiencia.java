package pe.csjp.transcriptor.entity.enums;

/** Ciclo de vida de una vista de la causa. */
public enum EstadoAudiencia implements ConEtiqueta {

    PROGRAMADA("Programada"),
    PREPARANDO_AUDIO("Preparando audio"),
    EN_COLA("En cola"),
    TRANSCRIBIENDO("Transcribiendo"),
    POR_IDENTIFICAR("Por identificar voces"),
    ANALIZANDO("Analizando con IA"),
    POR_REVISAR("Por revisar"),
    VALIDADA("Validada"),
    ERROR("Con error");

    private final String etiqueta;

    EstadoAudiencia(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
