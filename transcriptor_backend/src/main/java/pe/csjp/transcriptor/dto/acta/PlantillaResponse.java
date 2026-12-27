package pe.csjp.transcriptor.dto.acta;

import java.time.Instant;

/** Plantilla Word activa de una sala. numeroVersion null: aún se usa la de fábrica, sin crear. */
public record PlantillaResponse(
        Long salaId,
        String sala,
        String nombre,
        Integer numeroVersion,
        Instant actualizadaEn) {
}
