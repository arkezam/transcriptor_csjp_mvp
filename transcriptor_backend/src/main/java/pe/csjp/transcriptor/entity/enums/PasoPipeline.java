package pe.csjp.transcriptor.entity.enums;

/** Paso del pipeline que informa el worker en cada latido. */
public enum PasoPipeline implements ConEtiqueta {

    PREP("Preparación del audio"),
    ASR("Transcripción"),
    DIARIZACION("Hablantes"),
    UNION("Unión"),
    CLASIFICACION("Clasificación de actos"),
    REDACCION("Redacción");

    private final String etiqueta;

    PasoPipeline(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
