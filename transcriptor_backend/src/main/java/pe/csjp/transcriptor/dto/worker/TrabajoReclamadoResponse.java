package pe.csjp.transcriptor.dto.worker;

import java.time.Instant;
import java.util.List;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

/**
 * Lo que recibe el worker al reclamar. El audio se identifica por su uuid, sin número de expediente.
 *
 * <p>frases: solo en las transcripciones, los nombres de la audiencia y los términos del glosario para
 * reforzarlos en el modelo de transcripción, que de todos modos los escucha en el audio. El worker los
 * guarda en la carpeta del trabajo, que se borra al entregar, y nunca los pasa al LLM.
 */
public record TrabajoReclamadoResponse(
        Long id,
        TipoTrabajo tipo,
        String uuid,
        String extensionAudio,
        String sha256Audio,
        Double duracionAudioSeg,
        Integer minHablantes,
        Integer maxHablantes,
        Instant plazoHasta,
        List<String> frases) {
}
