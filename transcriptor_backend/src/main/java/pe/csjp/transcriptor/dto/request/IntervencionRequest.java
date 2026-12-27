package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;

/**
 * Estado completo de la intervención tal como queda en pantalla.
 * version: la que se leyó; si otra persona la cambió entretanto, responde 409.
 * textoActa null o vacío: vuelve a la fórmula (o queda por redactar).
 * rolCorregido: solo si en este tramo habla alguien distinto de la voz.
 */
public record IntervencionRequest(
        Long version,
        @NotNull TipoActo acto,
        SeccionActa seccion,
        LadoProcesal destino,
        @Size(max = 100) String subtipoIncidencia,
        TipoActo turno,
        @Size(max = 20000) String textoActa,
        boolean confirmada,
        RolInterviniente rolCorregido,
        Integer indiceJuezCorregido) {
}
