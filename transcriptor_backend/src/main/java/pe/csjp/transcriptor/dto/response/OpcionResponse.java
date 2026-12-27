package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.ConEtiqueta;

public record OpcionResponse(String codigo, String etiqueta) {

    public static OpcionResponse de(ConEtiqueta e) {
        return new OpcionResponse(e.name(), e.getEtiqueta());
    }
}
