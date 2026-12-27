package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Posición de la primera palabra de la nueva intervención (desde 0). */
public record DivisionRequest(@NotNull @Min(1) Integer indicePalabra) {
}
