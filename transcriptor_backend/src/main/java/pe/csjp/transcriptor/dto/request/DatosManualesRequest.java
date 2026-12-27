package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

/** Datos del contorno del acta que no salen del audio. */
public record DatosManualesRequest(LocalTime horaInicio, LocalTime horaFin, @Size(max = 1000) String notaPie,
                                   LocalDate fechaEstrado, LocalTime horaEstrado) {
}
