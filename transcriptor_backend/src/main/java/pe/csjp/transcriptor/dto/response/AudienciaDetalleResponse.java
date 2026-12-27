package pe.csjp.transcriptor.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import pe.csjp.transcriptor.dto.AsistenciaDto;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;

/** Ficha de la audiencia: pantalla «Expediente» del portal. */
public record AudienciaDetalleResponse(
        Long id,
        String sala,
        String idExterno,
        Integer orden,
        Boolean informeOral,
        LocalDateTime fechaHora,
        EstadoAudiencia estado,
        String estadoEtiqueta,
        ExpedienteResponse expediente,
        String relator,
        String secretario,
        List<MiembroColegiadoResponse> colegiado,
        List<AbogadoResponse> abogados,
        TipoResolucion tipoResolucion,
        Apelante apelante,
        AsistenciaDto asistencia,
        LocalTime horaInicio,
        LocalTime horaFin,
        String notaPie,
        LocalDate fechaEstrado,
        LocalTime horaEstrado,
        List<String> avisos,
        Double duracionTranscripcionSeg,
        Double porVecinoPct,
        Instant clasificadaEn,
        String modeloIa,
        GrabacionResponse grabacion,
        TrabajoResponse trabajo,
        String validadaPor,
        Instant validadaEn,
        Instant literalEliminadoEn) {
}
