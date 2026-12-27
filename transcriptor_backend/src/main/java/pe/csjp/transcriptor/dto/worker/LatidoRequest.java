package pe.csjp.transcriptor.dto.worker;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import pe.csjp.transcriptor.entity.enums.PasoPipeline;

public record LatidoRequest(PasoPipeline paso, @Min(0) @Max(100) Integer avance) {
}
