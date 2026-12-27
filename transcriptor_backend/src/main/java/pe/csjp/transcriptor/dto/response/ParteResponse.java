package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.LadoProcesal;

public record ParteResponse(Long id, LadoProcesal lado, String nombre, String documento, String domicilioProcesal) {
}
