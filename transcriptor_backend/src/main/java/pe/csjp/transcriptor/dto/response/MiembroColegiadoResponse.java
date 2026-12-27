package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.CargoColegiado;

public record MiembroColegiadoResponse(String nombre, CargoColegiado cargo, boolean directorDebates) {
}
