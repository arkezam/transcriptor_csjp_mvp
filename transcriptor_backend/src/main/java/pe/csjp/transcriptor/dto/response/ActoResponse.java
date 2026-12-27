package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRedaccion;

public record ActoResponse(String codigo, String etiqueta, TipoRedaccion tipoRedaccion, SeccionActa seccionPorDefecto,
                           boolean requiereConfirmacion, boolean requiereDestino, boolean entraEnActa) {

    public static ActoResponse de(TipoActo a) {
        return new ActoResponse(a.name(), a.getEtiqueta(), a.getTipoRedaccion(), a.getSeccionPorDefecto(),
                a.isRequiereConfirmacion(), a.isRequiereDestino(), a.entraEnActa());
    }
}
