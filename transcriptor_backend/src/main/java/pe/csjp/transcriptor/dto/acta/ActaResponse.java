package pe.csjp.transcriptor.dto.acta;

import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;

import java.time.Instant;
import java.util.List;

/**
 * Pantalla «Acta». documento: el borrador al día o, si está validada, la versión validada tal cual.
 */
public record ActaResponse(
        Long audienciaId,
        EstadoAudiencia estado,
        boolean validada,
        String validadaPor,
        Instant validadaEn,
        Instant literalEliminadoEn,
        boolean borraLiteralAlValidar,
        ActaDocumento documento,
        List<ActaVersionResponse> versiones) {
}
