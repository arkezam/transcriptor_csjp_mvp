package pe.csjp.transcriptor.entity.enums;

/** Cómo se genera el texto del acta para un acto. */
public enum TipoRedaccion implements ConEtiqueta {

    FORMULA("Fórmula fija de la plantilla"),
    INFORME("Informe con datos del expediente"),
    RESUMEN("Resumen en tercera persona"),
    OFICIAL("Texto oficial insertado por Relatoría"),
    BREVE("Respuesta breve confirmada"),
    FUERA("Fuera del acta");

    private final String etiqueta;

    TipoRedaccion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
