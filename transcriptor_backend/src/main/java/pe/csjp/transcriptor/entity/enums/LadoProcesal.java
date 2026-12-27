package pe.csjp.transcriptor.entity.enums;

/** Lado del proceso. */
public enum LadoProcesal implements ConEtiqueta {

    DEMANDANTE("Demandante"),
    DEMANDADO("Demandado");

    private final String etiqueta;

    LadoProcesal(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
