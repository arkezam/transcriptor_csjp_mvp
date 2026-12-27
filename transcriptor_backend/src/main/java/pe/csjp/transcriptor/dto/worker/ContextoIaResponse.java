package pe.csjp.transcriptor.dto.worker;

import java.util.List;
import pe.csjp.transcriptor.dto.response.ActoResponse;
import pe.csjp.transcriptor.dto.response.OpcionResponse;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

/**
 * Lo que el LLM necesita para clasificar y redactar. Sin nombres de las personas ni número de
 * expediente: solo roles. El texto literal sí va, porque es lo que se resume.
 */
public record ContextoIaResponse(
        Long trabajoId,
        TipoTrabajo tipo,
        TipoResolucion tipoResolucion,
        Apelante apelante,
        List<ActoResponse> actos,
        List<OpcionResponse> secciones,
        List<String> subtiposIncidencia,
        List<IntervencionIa> intervenciones) {

    /**
     * clasificacionManual: Relatoría la clasificó; no proponer otro acto.
     * textoManual: Relatoría escribió el texto; no redactarlo.
     * redactar: en REDACCION, las pedidas; en ANALISIS_IA, resúmenes e informes según el acto actual
     * (si el LLM cambia el acto, el servidor vuelve a decidir con el acto nuevo).
     */
    public record IntervencionIa(
            Long id,
            int orden,
            double inicioSeg,
            double finSeg,
            String hablante,
            LadoProcesal lado,
            String texto,
            TipoActo acto,
            SeccionActa seccion,
            LadoProcesal destino,
            boolean clasificacionManual,
            boolean textoManual,
            boolean redactar) {
    }
}
