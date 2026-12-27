package pe.csjp.transcriptor.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.PalabraJson;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Tramo;
import pe.csjp.transcriptor.entity.Palabra;

class AsignadorPalabrasTest {

    private static PalabraJson w(String t, double ini, double fin, String hablante) {
        return new PalabraJson(t, ini, fin, hablante, null);
    }

    @Test
    void repartePalabrasEnOrdenEntreIntervenciones() {
        List<Tramo> tramos = List.of(
                new Tramo(0.0, 1.2, "SPEAKER_00", "Buenos días señores"),
                new Tramo(1.5, 2.4, "SPEAKER_01", "Buenos días"),
                new Tramo(2.6, 3.0, "SPEAKER_00", "Gracias"));
        List<PalabraJson> palabras = List.of(
                w("Buenos", 0.0, 0.4, "SPEAKER_00"), w("días", 0.4, 0.8, "SPEAKER_00"), w("señores", 0.8, 1.2, "SPEAKER_00"),
                w("Buenos", 1.5, 1.9, "SPEAKER_01"), w("días", 1.9, 2.4, "SPEAKER_01"),
                w("Gracias", 2.6, 3.0, "SPEAKER_00"));

        List<List<Palabra>> r = AsignadorPalabras.asignar(tramos, palabras);

        assertThat(r).hasSize(3);
        assertThat(r.get(0)).extracting(Palabra::texto).containsExactly("Buenos", "días", "señores");
        assertThat(r.get(1)).extracting(Palabra::texto).containsExactly("Buenos", "días");
        assertThat(r.get(2)).extracting(Palabra::texto).containsExactly("Gracias");
        assertThat(r.get(2).getFirst().inicio()).isEqualTo(2.6);
    }

    @Test
    void palabrasSinHablanteVanAlTramoSinVoz() {
        List<Tramo> tramos = List.of(
                new Tramo(0.0, 0.5, null, "eh"),
                new Tramo(0.6, 1.0, "SPEAKER_00", "Sí"));
        List<PalabraJson> palabras = List.of(w("eh", 0.0, 0.5, null), w("Sí", 0.6, 1.0, "SPEAKER_00"));

        List<List<Palabra>> r = AsignadorPalabras.asignar(tramos, palabras);

        assertThat(r.get(0)).extracting(Palabra::texto).containsExactly("eh");
        assertThat(r.get(1)).extracting(Palabra::texto).containsExactly("Sí");
    }

    @Test
    void saltaPalabrasHuerfanasSinTrabarse() {
        List<Tramo> tramos = List.of(new Tramo(1.0, 2.0, "SPEAKER_00", "Conforme"));
        List<PalabraJson> palabras = List.of(w("ruido", 0.1, 0.3, "SPEAKER_09"), w("Conforme", 1.0, 2.0, "SPEAKER_00"));

        List<List<Palabra>> r = AsignadorPalabras.asignar(tramos, palabras);

        assertThat(r.get(0)).extracting(Palabra::texto).containsExactly("Conforme");
    }
}
