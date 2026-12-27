package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.Size;
import java.util.List;

/** Intervenciones a redactar con IA. Vacío: todos los resúmenes e informes que aún no tienen texto. */
public record RedaccionIaRequest(@Size(max = 500) List<Long> intervencionesIds) {
}
