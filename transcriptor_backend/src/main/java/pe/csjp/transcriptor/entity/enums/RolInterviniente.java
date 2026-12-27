package pe.csjp.transcriptor.entity.enums;

/** Quién habla. Presidente y director de debates salen del colegiado (indiceJuez). */
public enum RolInterviniente implements ConEtiqueta {

    JUEZ("Juez superior"),
    RELATOR("Relator"),
    SECRETARIO("Secretario(a)"),
    ABOGADO_DEMANDANTE("Abogado del demandante"),
    DEMANDANTE("Parte demandante"),
    ABOGADO_DEMANDADO("Abogado del demandado"),
    DEMANDADO("Parte demandada"),
    OTRO("Otra voz o ruido");

    private final String etiqueta;

    RolInterviniente(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
