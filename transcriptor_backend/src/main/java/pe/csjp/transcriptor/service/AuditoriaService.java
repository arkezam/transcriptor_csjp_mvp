package pe.csjp.transcriptor.service;

public interface AuditoriaService {

    /** Registra quién hizo qué. Se une a la transacción de quien llama. */
    void registrar(String accion, String entidad, Long entidadId, String detalle);
}
