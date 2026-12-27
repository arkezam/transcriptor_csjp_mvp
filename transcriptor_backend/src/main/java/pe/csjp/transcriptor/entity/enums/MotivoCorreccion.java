package pe.csjp.transcriptor.entity.enums;

/** Por qué el corrector cambió unas palabras de la transcripción. */
public enum MotivoCorreccion implements ConEtiqueta {

    GLOSARIO("Glosario"),
    NOMBRE("Nombre registrado en la audiencia"),
    EXPEDIENTE("Número de expediente"),
    SEDE("Ciudad de la sede");

    private final String etiqueta;

    MotivoCorreccion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
