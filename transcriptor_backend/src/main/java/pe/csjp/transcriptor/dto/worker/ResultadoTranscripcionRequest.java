package pe.csjp.transcriptor.dto.worker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/** El transcript.json que produce merge.py, tal cual. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResultadoTranscripcionRequest(
        Meta meta,
        Map<String, Object> qa,
        Map<String, Hablante> speakers,
        @NotNull List<@Valid Tramo> utterances,
        List<@Valid PalabraJson> words) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(
            @JsonProperty("asr_model") String modeloAsr,
            @JsonProperty("diar_pipeline") String diarizador,
            @JsonProperty("duration_s") Double duracionSeg,
            @JsonProperty("asr_refuerzo") Refuerzo refuerzo) {
    }
    /** Refuerzo de frases que usó el modelo de transcripción: cuántas y con qué peso. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Refuerzo(Integer frases, Double alfa) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hablante(
            String label,
            @JsonProperty("talk_time_s") Double segundosHabla,
            Integer intervenciones) {
    }

    /** Intervención: palabras seguidas de un mismo hablante. speakerId null: sin voz asignada. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tramo(
            double start,
            double end,
            @JsonProperty("speaker_id") String speakerId,
            @NotNull String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PalabraJson(
            @NotNull String word,
            double start,
            double end,
            String speaker,
            Double prob) {
    }

    /** % de palabras asignadas por vecindad, o null si el pipeline no lo informó. */
    public Double porVecinoPct() {
        Object v = qa == null ? null : qa.get("por_vecino_pct");
        return v instanceof Number n ? n.doubleValue() : null;
    }
}
