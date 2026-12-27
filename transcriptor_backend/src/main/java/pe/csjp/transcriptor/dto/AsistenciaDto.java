package pe.csjp.transcriptor.dto;

/** Quién asistió. null: sin marcar. */
public record AsistenciaDto(Boolean abogadoDemandante, Boolean demandante, Boolean abogadoDemandado, Boolean demandado) {
}
