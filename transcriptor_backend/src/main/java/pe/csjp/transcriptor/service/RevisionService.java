package pe.csjp.transcriptor.service;

import java.util.List;
import pe.csjp.transcriptor.dto.request.DivisionRequest;
import pe.csjp.transcriptor.dto.request.IntervencionRequest;
import pe.csjp.transcriptor.dto.request.VozRequest;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.dto.response.TranscripcionResponse;

/** Pantalla «Revisión»: voces, intervenciones y alertas. */
public interface RevisionService {

    TranscripcionResponse transcripcion(Long audienciaId);

    /**
     * Rol de una voz. Al confirmar la última, clasifica por reglas (si aún no se hizo) y, si está
     * activado, encola el análisis con IA. Devuelve la revisión completa: cambian los hablantes.
     */
    TranscripcionResponse actualizarVoz(Long audienciaId, Long vozId, VozRequest request);

    /** Vuelve a clasificar por reglas todo lo que no se clasificó a mano. */
    TranscripcionResponse clasificar(Long audienciaId);

    IntervencionResponse actualizarIntervencion(Long intervencionId, IntervencionRequest request);

    /** Corta la intervención antes de una palabra. Devuelve las dos partes. */
    List<IntervencionResponse> dividir(Long intervencionId, DivisionRequest request);

    /** Une la intervención con la anterior, que es la que queda. Devuelve el resultado. */
    IntervencionResponse unirConAnterior(Long intervencionId);

    List<AlertaResponse> alertas(Long audienciaId);

    void marcarRevisada(Long audienciaId, String clave);

    void desmarcarRevisada(Long audienciaId, String clave);
}
