package pe.csjp.transcriptor.service;

import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest;
import pe.csjp.transcriptor.entity.Audiencia;

public interface TranscripcionService {

    /** Reemplaza voces e intervenciones de la audiencia con el resultado del pipeline. */
    void reemplazar(Audiencia audiencia, ResultadoTranscripcionRequest resultado);
}
