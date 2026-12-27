package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;

public record ConteoEstadoResponse(EstadoAudiencia estado, Long total) {
}
