package pe.csjp.transcriptor.entity.enums;

/** Secciones del acta de vista de la causa. */
public enum SeccionActa implements ConEtiqueta {

    ACREDITACION("Acreditación de las partes"),
    INCIDENCIAS("Incidencias pendientes de resolver"),
    APELACION("Resolución materia de apelación"),
    EMISION("Emisión y notificación de la resolución");

    private final String etiqueta;

    SeccionActa(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
