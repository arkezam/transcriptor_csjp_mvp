package pe.csjp.transcriptor.dto.response;

import java.time.Instant;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.PasoPipeline;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

/** Avance del trabajo en el PC con GPU, para mostrarlo en el portal. */
public record TrabajoResponse(
        Long id,
        TipoTrabajo tipo,
        EstadoTrabajo estado,
        PasoPipeline paso,
        int avance,
        int intentos,
        String worker,
        Instant plazoHasta,
        String error) {
}
