package pe.csjp.transcriptor.dto.response;

import java.util.List;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRedaccion;

/**
 * Una fila de la pantalla «Revisión»: lo que se dijo y lo que va al acta.
 * rol e indiceJuez: los efectivos (corrección del tramo o rol de la voz).
 * textoFormula: la fórmula del acto, si tiene. textoFinal: lo que irá al acta ("" si falta redactar).
 */
public record IntervencionResponse(
        Long id,
        Long version,
        int orden,
        double inicioSeg,
        double finSeg,
        Long vozId,
        String vozEtiqueta,
        RolInterviniente rol,
        Integer indiceJuez,
        boolean rolCorregido,
        String hablante,
        String textoLiteral,
        List<Palabra> palabras,
        TipoActo acto,
        String actoEtiqueta,
        TipoRedaccion tipoRedaccion,
        boolean enActa,
        SeccionActa seccion,
        LadoProcesal destino,
        String subtipoIncidencia,
        TipoActo turno,
        boolean clasificacionManual,
        String textoActa,
        OrigenTexto origenTexto,
        String textoFormula,
        String textoFinal,
        List<String> citas,
        boolean confirmada) {
}
