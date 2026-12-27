package pe.csjp.transcriptor.entity;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Palabra con su tiempo, para el audio sincronizado. Se guarda en JSON dentro de la intervención
 * y se borra junto con el texto literal al validar el acta.
 *
 * @param prob        confianza del modelo (solo Whisper la entrega)
 * @param correccion  el corrector la cambió: qué decía y por qué
 * @param sinCorregir Relatoría deshizo una corrección aquí: el corrector no la vuelve a tocar
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Palabra(String texto, double inicio, double fin, Double prob, Correccion correccion, Boolean sinCorregir) {

    public Palabra(String texto, double inicio, double fin, Double prob) {
        this(texto, inicio, fin, prob, null, null);
    }

    /** Ni corregida ni protegida: el corrector puede cambiarla. */
    public boolean corregible() {
        return correccion == null && !Boolean.TRUE.equals(sinCorregir);
    }
}
