package pe.csjp.transcriptor.entity.converter;

import jakarta.persistence.Converter;
import java.util.List;

import tools.jackson.core.type.TypeReference;

@Converter
public class ListaIdsConverter extends JsonConverter<List<Long>> {

    public ListaIdsConverter() {
        super(new TypeReference<>() {
        });
    }
}
