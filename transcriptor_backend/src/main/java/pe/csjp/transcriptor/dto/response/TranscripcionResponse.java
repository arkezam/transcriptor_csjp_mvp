package pe.csjp.transcriptor.dto.response;

import java.time.Instant;
import java.util.List;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;

/**
 * Pantalla «Revisión» completa. trabajo: el más reciente de la audiencia (transcripción o IA).
 * literalEliminado: el acta se validó y se borró lo que se dijo; queda solo el texto del acta.
 */
public record TranscripcionResponse(
        Long audienciaId,
        EstadoAudiencia estado,
        Double duracionSeg,
        Double porVecinoPct,
        String modeloAsr,
        Instant clasificadaEn,
        String modeloIa,
        boolean vocesConfirmadas,
        boolean literalEliminado,
        List<VozResponse> voces,
        List<IntervencionResponse> intervenciones,
        TrabajoResponse trabajo) {
}
