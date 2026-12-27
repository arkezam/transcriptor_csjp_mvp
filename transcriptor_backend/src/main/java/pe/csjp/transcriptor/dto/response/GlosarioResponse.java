package pe.csjp.transcriptor.dto.response;

import java.time.Instant;
import java.util.List;

public record GlosarioResponse(
        Long id,
        Long version,
        String correcto,
        List<String> variantes,
        boolean activo,
        String nota,
        Instant actualizadoEn) {
}
