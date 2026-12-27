package pe.csjp.transcriptor.entity.enums;

/** Cargo en el colegiado, por orden en la agenda. */
public enum CargoColegiado implements ConEtiqueta {

    PRESIDENTE("Presidente"),
    PRIMER_INTEGRANTE("Primer integrante"),
    SEGUNDO_INTEGRANTE("Segundo integrante"),
    INTEGRANTE("Integrante");

    private final String etiqueta;

    CargoColegiado(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }

    /** La agenda lista al colegiado en orden: presidente, primer y segundo integrante. */
    public static CargoColegiado porPosicion(int indice) {
        return switch (indice) {
            case 0 -> PRESIDENTE;
            case 1 -> PRIMER_INTEGRANTE;
            case 2 -> SEGUNDO_INTEGRANTE;
            default -> INTEGRANTE;
        };
    }
}
