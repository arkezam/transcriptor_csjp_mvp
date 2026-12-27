package pe.csjp.transcriptor.entity.enums;

/** Estado de un trabajo en la cola del worker. */
public enum EstadoTrabajo implements ConEtiqueta {

    EN_COLA("En cola"),
    EN_PROCESO("En proceso"),
    TERMINADO("Terminado"),
    FALLIDO("Fallido"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoTrabajo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
