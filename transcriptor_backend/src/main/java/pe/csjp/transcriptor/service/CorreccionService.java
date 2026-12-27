package pe.csjp.transcriptor.service;

import java.util.List;
import pe.csjp.transcriptor.dto.response.CorreccionResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.service.reglas.CorrectorTranscripcion.Vocabulario;

/** Corrección de la transcripción con los nombres de la audiencia y el glosario. */
public interface CorreccionService {

    /** Nombres de jueces, relator, secretario, partes y abogados; expediente; sede; glosario activo. */
    Vocabulario vocabulario(Audiencia audiencia);

    /** Corrige palabras, literal y texto de la IA de estas intervenciones. No guarda. Devuelve cuántos cambios hizo. */
    int corregir(Audiencia audiencia, List<Intervencion> lista);

    /** Vuelve a corregir toda la audiencia con el glosario actual (lo deshecho a mano no se toca). */
    CorreccionResponse corregirAudiencia(Long audienciaId);

    /** Deshace una corrección: vuelve lo que transcribió el modelo. */
    IntervencionResponse deshacer(Long intervencionId, int grupo);
}
