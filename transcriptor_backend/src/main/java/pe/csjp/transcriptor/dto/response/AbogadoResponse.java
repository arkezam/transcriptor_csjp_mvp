package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;

public record AbogadoResponse(Long id, LadoProcesal lado, TipoRepresentante tipo, String nombre, String colegiatura,
                              String casillaElectronica, String casillaJudicial, String telefono,
                              Boolean asistio) {
}
