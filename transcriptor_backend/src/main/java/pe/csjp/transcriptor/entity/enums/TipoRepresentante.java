package pe.csjp.transcriptor.entity.enums;

/** Quién representa a una parte en la audiencia. */
public enum TipoRepresentante implements ConEtiqueta {

    ABOGADO("Abogado(a)"),
    PROCURADOR("Procurador"),
    APODERADO("Apoderado");

    private final String etiqueta;

    TipoRepresentante(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
