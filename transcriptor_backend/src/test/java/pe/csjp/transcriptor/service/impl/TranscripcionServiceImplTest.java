package pe.csjp.transcriptor.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Meta;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Refuerzo;

class TranscripcionServiceImplTest {

    @Test
    void el_modelo_deja_constancia_del_refuerzo_de_frases() {
        assertThat(TranscripcionServiceImpl.modeloAsr(new Meta("nvidia/canary-1b-v2", "pyannote", 60.0, new Refuerzo(42, 1.0))))
                .isEqualTo("nvidia/canary-1b-v2 · refuerzo de 42 frases");
        assertThat(TranscripcionServiceImpl.modeloAsr(new Meta("nvidia/canary-1b-v2", "pyannote", 60.0, new Refuerzo(1, 1.0))))
                .isEqualTo("nvidia/canary-1b-v2 · refuerzo de 1 frase");
        assertThat(TranscripcionServiceImpl.modeloAsr(new Meta("nvidia/canary-1b-v2", "pyannote", 60.0, new Refuerzo(0, 1.0))))
                .isEqualTo("nvidia/canary-1b-v2");
        assertThat(TranscripcionServiceImpl.modeloAsr(new Meta("nvidia/canary-1b-v2", "pyannote", 60.0, null)))
                .isEqualTo("nvidia/canary-1b-v2");
        assertThat(TranscripcionServiceImpl.modeloAsr(null)).isNull();
    }
}
