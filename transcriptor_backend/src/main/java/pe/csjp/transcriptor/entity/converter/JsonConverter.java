package pe.csjp.transcriptor.entity.converter;

import jakarta.persistence.AttributeConverter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Guarda un valor como texto JSON en una columna. */
public abstract class JsonConverter<T> implements AttributeConverter<T, String> {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TypeReference<T> tipo;

    protected JsonConverter(TypeReference<T> tipo) {
        this.tipo = tipo;
    }

    @Override
    public String convertToDatabaseColumn(T valor) {
        return valor == null ? null : JSON.writeValueAsString(valor);
    }

    @Override
    public T convertToEntityAttribute(String json) {
        return json == null || json.isBlank() ? null : JSON.readValue(json, tipo);
    }
}
