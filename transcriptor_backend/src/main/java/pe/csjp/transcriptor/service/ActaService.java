package pe.csjp.transcriptor.service;

import pe.csjp.transcriptor.dto.acta.ActaResponse;
import pe.csjp.transcriptor.dto.acta.ActaVersionResponse;
import pe.csjp.transcriptor.dto.acta.ArchivoDescarga;
import pe.csjp.transcriptor.dto.acta.FormatoActa;
import pe.csjp.transcriptor.dto.request.ReaperturaRequest;
import pe.csjp.transcriptor.dto.request.ValidacionRequest;
import pe.csjp.transcriptor.dto.request.VersionRequest;

public interface ActaService {

    ActaResponse obtener(Long audienciaId);

    /** Guarda el borrador tal como está ahora. */
    ActaVersionResponse guardarVersion(Long audienciaId, VersionRequest request);

    /**
     * Valida el acta: sin controles abiertos, congela las fórmulas en el texto, guarda la versión y su
     * Word y, si está configurado, borra la transcripción literal.
     */
    ActaResponse validar(Long audienciaId, ValidacionRequest request);

    /** Vuelve a borrador. La versión validada queda en el historial. */
    ActaResponse reabrir(Long audienciaId, ReaperturaRequest request);

    /** numeroVersion null: el acta vigente (la validada o el borrador al día). */
    ArchivoDescarga documento(Long audienciaId, Integer numeroVersion, FormatoActa formato);
}
