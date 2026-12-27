package pe.csjp.transcriptor.dto.response;

import java.time.LocalDateTime;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;

/** Una fila de la bandeja. */
public record BandejaFilaResponse(
        Long id,
        String numeroExpediente,
        String demandantes,
        String demandados,
        String materia,
        LocalDateTime fechaHora,
        Integer orden,
        EstadoAudiencia estado,
        String estadoEtiqueta) {
}
