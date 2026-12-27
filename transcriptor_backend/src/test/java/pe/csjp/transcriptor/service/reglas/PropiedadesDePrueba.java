package pe.csjp.transcriptor.service.reglas;

import org.springframework.util.unit.DataSize;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** Solo lo que usan las reglas: audio y acta. */
public final class PropiedadesDePrueba {

    private PropiedadesDePrueba() {
    }

    public static AppProperties crear() {
        return new AppProperties(Path.of("datos"), null, null, new AppProperties.Audio(FormatoAudio.FLAC, 2.0, Duration.ofHours(24)),
                null, null, null, null, null, null,
                new AppProperties.Acta("Corte Superior de Justicia de Puno", "soffice", Duration.ofMinutes(2), true, DataSize.ofMegabytes(5),
                        false, true),
                List.of(), null);
    }
}
