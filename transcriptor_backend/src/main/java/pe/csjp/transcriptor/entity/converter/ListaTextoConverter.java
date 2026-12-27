package pe.csjp.transcriptor.entity.converter;

import jakarta.persistence.Converter;
import java.util.List;

import tools.jackson.core.type.TypeReference;

@Converter
public class ListaTextoConverter extends JsonConverter<List<String>> {

    public ListaTextoConverter() {
        super(new TypeReference<>() {
        });
    }
}
