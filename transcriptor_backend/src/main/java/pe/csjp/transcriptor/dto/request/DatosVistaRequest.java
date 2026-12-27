package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.Min;
import pe.csjp.transcriptor.dto.AsistenciaDto;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;

/** Lo que el JSON de la agenda no trae y marca Relatoría. */
public record DatosVistaRequest(
        TipoResolucion tipoResolucion,
        Apelante apelante,
        /* Posición en el colegiado de quien dirige el debate. */
        @Min(0) Integer indiceDirector,
        AsistenciaDto asistencia) {
}
