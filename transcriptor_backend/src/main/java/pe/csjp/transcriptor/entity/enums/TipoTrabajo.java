package pe.csjp.transcriptor.entity.enums;

/** Trabajos que hace el PC con GPU. */
public enum TipoTrabajo implements ConEtiqueta {

    TRANSCRIPCION("Transcripción y hablantes"),
    ANALISIS_IA("Clasificación y redacción con IA"),
    REDACCION("Nueva redacción con IA");

    private final String etiqueta;

    TipoTrabajo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
