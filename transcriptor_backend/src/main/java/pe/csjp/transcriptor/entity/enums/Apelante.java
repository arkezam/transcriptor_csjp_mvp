package pe.csjp.transcriptor.entity.enums;

/** Quién apela. De este dato salen los roles de apelante y recurrido. */
public enum Apelante implements ConEtiqueta {

    DEMANDANTE("Demandante"),
    DEMANDADO("Demandado"),
    AMBOS("Ambas partes");

    private final String etiqueta;

    Apelante(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
