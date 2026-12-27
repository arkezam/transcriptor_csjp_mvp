package pe.csjp.transcriptor.entity.converter;

import jakarta.persistence.Converter;
import java.util.List;
import pe.csjp.transcriptor.entity.Palabra;
import tools.jackson.core.type.TypeReference;

@Converter
public class PalabrasConverter extends JsonConverter<List<Palabra>> {

    public PalabrasConverter() {
        super(new TypeReference<>() {
        });
    }
}
