package pe.csjp.transcriptor.service;

import pe.csjp.transcriptor.dto.request.RedaccionIaRequest;
import pe.csjp.transcriptor.dto.response.TrabajoResponse;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;

/** Trabajos para el LLM del PC con GPU: clasificar actos y redactar resúmenes e informes. */
public interface AnalisisIaService {

    /** Clasificación y redacción de toda la audiencia. Exige las voces confirmadas. */
    TrabajoResponse encolarAnalisis(Long audienciaId);

    /** Solo redactar las intervenciones indicadas (o todas las pendientes). */
    TrabajoResponse encolarRedaccion(Long audienciaId, RedaccionIaRequest request);

    /** Para el worker: lo que el LLM necesita, sin nombres. */
    ContextoIaResponse contexto(TrabajoTranscripcion trabajo);

    /** Aplica el resultado del LLM respetando lo que Relatoría hizo a mano. */
    void aplicar(TrabajoTranscripcion trabajo, ResultadoAnalisisRequest resultado);
}
