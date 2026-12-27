package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.Size;

/** Guardar una versión del borrador, con una nota opcional. */
public record VersionRequest(@Size(max = 500) String comentario) {
}
