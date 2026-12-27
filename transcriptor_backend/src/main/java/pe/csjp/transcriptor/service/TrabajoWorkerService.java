package pe.csjp.transcriptor.service;

import java.util.Optional;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse;
import pe.csjp.transcriptor.dto.worker.FallaRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.dto.worker.LatidoRequest;
import pe.csjp.transcriptor.dto.worker.LatidoResponse;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest;
import pe.csjp.transcriptor.dto.worker.TrabajoReclamadoResponse;

/** Cola del PC con GPU. El worker siempre inicia la conexión. */
public interface TrabajoWorkerService {

    /** Entrega el trabajo más antiguo en cola, con plazo. Vacío si no hay trabajo. */
    Optional<TrabajoReclamadoResponse> reclamar(String worker);

    /** uuid de la grabación del trabajo, si el trabajo sigue siendo de este worker. */
    String uuidAudio(Long trabajoId, String worker);

    /** Renueva el plazo e informa el avance. */
    LatidoResponse latido(Long trabajoId, String worker, LatidoRequest request);

    /** Guarda transcript.json. Recibirlo dos veces no duplica datos. */
    void recibirTranscripcion(Long trabajoId, String worker, ResultadoTranscripcionRequest resultado);

    /** Trabajo de IA: intervenciones y catálogos para el LLM. */
    ContextoIaResponse contexto(Long trabajoId, String worker);

    /** Trabajo de IA: clasificaciones y redacciones. Enviarlo de nuevo no cambia nada. */
    void recibirAnalisis(Long trabajoId, String worker, ResultadoAnalisisRequest resultado);

    void informarFalla(Long trabajoId, String worker, FallaRequest request);

    /** Devuelve a la cola los trabajos cuyo worker dejó de dar latidos. */
    int vencerPlazos();
}
