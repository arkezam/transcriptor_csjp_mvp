package pe.csjp.transcriptor.dto.acta;

import pe.csjp.transcriptor.entity.enums.EstadoActa;

import java.time.Instant;

/** Una versión guardada del acta. sha256Documento: solo las validadas, que guardan su Word. */
public record ActaVersionResponse(
        Long id,
        int numero,
        EstadoActa estado,
        String autor,
        Instant creadaEn,
        String comentario,
        String sha256Documento) {
}
