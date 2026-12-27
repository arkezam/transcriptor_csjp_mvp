package pe.csjp.transcriptor.entity.enums;

/** De dónde salió el texto del acta de una intervención. */
public enum OrigenTexto implements ConEtiqueta {

    FORMULA("Fórmula"),
    IA("Redactado por IA"),
    MANUAL("Editado a mano");

    private final String etiqueta;

    OrigenTexto(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
