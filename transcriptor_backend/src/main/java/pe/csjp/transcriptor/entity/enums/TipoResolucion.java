package pe.csjp.transcriptor.entity.enums;

/** Qué se apela. El JSON de la agenda no lo trae: lo marca Relatoría. */
public enum TipoResolucion implements ConEtiqueta {

    SENTENCIA("Sentencia"),
    AUTO("Auto");

    private final String etiqueta;

    TipoResolucion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
