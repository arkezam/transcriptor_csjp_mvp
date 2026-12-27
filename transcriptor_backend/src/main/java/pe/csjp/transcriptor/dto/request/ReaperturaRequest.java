package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReaperturaRequest(
        @NotBlank(message = "Indica por qué se reabre el acta.") @Size(max = 500) String motivo) {
}
