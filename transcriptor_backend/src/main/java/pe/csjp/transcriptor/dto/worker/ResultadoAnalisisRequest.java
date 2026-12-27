package pe.csjp.transcriptor.dto.worker;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;

/**
 * Resultado del LLM. El servidor no aplica una clasificación sobre lo que Relatoría clasificó a mano,
 * ni un texto sobre lo que escribió a mano, ni redacta fórmulas o resoluciones.
 * citas: frases copiadas del literal que sustentan la redacción; el servidor las verifica.
 */
public record ResultadoAnalisisRequest(
        @NotBlank @Size(max = 150) String modelo,
        @Size(max = 50) String versionPrompt,
        List<@Valid Clasificacion> clasificaciones,
        List<@Valid Redaccion> redacciones) {

    public record Clasificacion(
            @NotNull Long intervencionId,
            @NotNull TipoActo acto,
            SeccionActa seccion,
            LadoProcesal destino,
            @Size(max = 100) String subtipoIncidencia,
            TipoActo turno) {
    }

    public record Redaccion(
            @NotNull Long intervencionId,
            @NotBlank @Size(max = 5000) String texto,
            @Size(max = 4) List<@Size(max = 500) String> citas) {
    }
}
