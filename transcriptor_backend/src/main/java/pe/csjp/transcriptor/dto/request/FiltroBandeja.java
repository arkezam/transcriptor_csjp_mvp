package pe.csjp.transcriptor.dto.request;

import java.time.LocalDate;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;

/** Filtros de la bandeja. Todos opcionales. */
public record FiltroBandeja(EstadoAudiencia estado, String texto, LocalDate desde, LocalDate hasta) {
}
