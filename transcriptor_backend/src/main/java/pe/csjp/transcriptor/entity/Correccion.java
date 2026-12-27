package pe.csjp.transcriptor.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import pe.csjp.transcriptor.entity.enums.MotivoCorreccion;

/**
 * Marca de una palabra que cambió el corrector de la transcripción.
 *
 * @param grupo las palabras de un mismo cambio comparten el número (único dentro de la intervención)
 * @param antes lo que transcribió el modelo, con sus tiempos; solo en la primera palabra del grupo.
 *              Sirve para mostrarlo en la revisión y para deshacer el cambio.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Correccion(int grupo, MotivoCorreccion motivo, List<Palabra> antes) {
}
