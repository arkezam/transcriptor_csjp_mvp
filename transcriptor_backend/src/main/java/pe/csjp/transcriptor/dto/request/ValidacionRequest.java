package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/** contrastada: quien valida declara que comparó el acta con la grabación. */
public record ValidacionRequest(
        @AssertTrue(message = "Confirma que contrastaste el acta con la grabación.") boolean contrastada,
        @Size(max = 500) String comentario) {
}
