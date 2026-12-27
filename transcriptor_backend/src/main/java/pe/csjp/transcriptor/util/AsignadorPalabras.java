package pe.csjp.transcriptor.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.PalabraJson;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Tramo;
import pe.csjp.transcriptor.entity.Palabra;

/**
 * Reparte las palabras de transcript.json entre sus intervenciones. merge.py arma cada
 * intervención con palabras seguidas del mismo hablante, así que basta recorrerlas en orden.
 */
public final class AsignadorPalabras {

    private static final double MARGEN_SEG = 0.005;

    private AsignadorPalabras() {
    }

    public static List<List<Palabra>> asignar(List<Tramo> tramos, List<PalabraJson> palabras) {
        List<List<Palabra>> resultado = new ArrayList<>(tramos.size());
        int k = 0;
        for (Tramo t : tramos) {
            List<Palabra> propias = new ArrayList<>();
            while (k < palabras.size()) {
                PalabraJson w = palabras.get(k);
                boolean dentro = w.start() >= t.start() - MARGEN_SEG && w.end() <= t.end() + MARGEN_SEG;
                if (dentro && Objects.equals(w.speaker(), t.speakerId())) {
                    propias.add(new Palabra(w.word(), w.start(), w.end(), w.prob()));
                    k++;
                } else if (w.end() <= t.start() + MARGEN_SEG) {
                    k++; // palabra anterior al tramo que ninguna intervención tomó
                } else {
                    break; // pertenece a una intervención siguiente
                }
            }
            resultado.add(propias);
        }
        return resultado;
    }
}
