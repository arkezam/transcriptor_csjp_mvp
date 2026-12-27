package pe.csjp.transcriptor.dto.response;

import java.util.List;

public record ExpedienteResponse(Long id, String numero, String materia, String proceso, String procedencia,
                                 String resolucionApelada, List<ParteResponse> partes) {
}
