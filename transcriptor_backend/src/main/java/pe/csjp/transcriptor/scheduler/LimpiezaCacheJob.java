package pe.csjp.transcriptor.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.service.GrabacionService;

/** Borra las copias de audio traídas del SFTP que nadie escuchó en el último día. */
@Slf4j
@Component
@RequiredArgsConstructor
public class LimpiezaCacheJob {

    private final GrabacionService grabaciones;

    @Scheduled(cron = "${app.audio.limpieza-cron:0 30 * * * *}")
    public void ejecutar() {
        int n = grabaciones.limpiarCacheAudio();
        if (n > 0) {
            log.info("{} audios borrados de la caché", n);
        }
    }
}
