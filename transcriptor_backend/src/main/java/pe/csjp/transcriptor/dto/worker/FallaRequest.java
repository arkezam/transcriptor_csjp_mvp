package pe.csjp.transcriptor.dto.worker;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pe.csjp.transcriptor.entity.enums.PasoPipeline;

/** reintentable=false: el audio no sirve (dañado, sin voz) y no tiene sentido volver a intentarlo. */
public record FallaRequest(PasoPipeline paso, @NotBlank @Size(max = 2000) String mensaje, boolean reintentable) {
}
