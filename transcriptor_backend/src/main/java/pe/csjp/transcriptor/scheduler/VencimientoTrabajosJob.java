package pe.csjp.transcriptor.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.service.TrabajoWorkerService;

/** Si el PC se apaga, deja de dar latidos: al vencer el plazo, el trabajo vuelve solo a la cola. */
@Slf4j
@Component
@RequiredArgsConstructor
public class VencimientoTrabajosJob {

    private final TrabajoWorkerService trabajos;

    @Scheduled(fixedDelayString = "${app.worker.revision-ms:60000}", initialDelayString = "${app.worker.revision-ms:60000}")
    public void ejecutar() {
        int n = trabajos.vencerPlazos();
        if (n > 0) {
            log.warn("{} trabajos sin latido volvieron a la cola o fallaron", n);
        }
    }
}
