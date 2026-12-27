package pe.csjp.transcriptor.dto.response;

import java.time.Instant;
import pe.csjp.transcriptor.entity.enums.EstadoGrabacion;

public record GrabacionResponse(
        String uuid,
        String nombreOriginal,
        long tamanoBytes,
        EstadoGrabacion estado,
        Double duracionAudioSeg,
        String sha256Audio,
        String error,
        Instant creadoEn,
        Instant procesadaEn) {
}
