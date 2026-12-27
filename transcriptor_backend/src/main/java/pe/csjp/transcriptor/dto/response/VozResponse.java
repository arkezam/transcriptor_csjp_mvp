package pe.csjp.transcriptor.dto.response;

import pe.csjp.transcriptor.entity.enums.RolInterviniente;

/** Voz detectada. nombreEnActa: cómo se la nombra en el acta según su rol. */
public record VozResponse(
        Long id,
        Long version,
        String etiqueta,
        RolInterviniente rol,
        Integer indiceJuez,
        String nombreEnActa,
        boolean confirmada,
        RolInterviniente rolSugerido,
        Integer indiceJuezSugerido,
        String motivoSugerencia,
        Double segundosHabla,
        int intervenciones,
        Double muestraInicioSeg) {
}
