package pe.csjp.transcriptor.dto.response;

/** Resultado de volver a corregir una audiencia: cuántos cambios y en cuántas intervenciones. */
public record CorreccionResponse(int correcciones, int intervenciones) {
}
