package pe.csjp.transcriptor.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Término del glosario.
 *
 * @param variantes cómo lo escribe la transcripción («de Mandada»); vacío: se busca por parecido
 * @param version   al editar, la que se leyó: evita pisar el cambio de otra persona
 */
public record GlosarioRequest(
        @NotBlank @Size(max = 200) String correcto,
        @Size(max = 20) List<@Size(max = 200) String> variantes,
        Boolean activo,
        @Size(max = 300) String nota,
        Long version) {
}
