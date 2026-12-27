package pe.csjp.transcriptor.dto.worker;

import java.time.Instant;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

/**
 * Lo que recibe el worker al reclamar. Sin nombres ni número de expediente: el audio se
 * identifica por su uuid.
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
        Instant plazoHasta) {
}
