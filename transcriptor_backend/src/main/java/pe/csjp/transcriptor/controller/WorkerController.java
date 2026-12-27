package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse;
import pe.csjp.transcriptor.dto.worker.FallaRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.dto.worker.LatidoRequest;
import pe.csjp.transcriptor.dto.worker.LatidoResponse;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest;
import pe.csjp.transcriptor.dto.worker.TrabajoReclamadoResponse;
import pe.csjp.transcriptor.service.GrabacionService;
import pe.csjp.transcriptor.service.TrabajoWorkerService;
import pe.csjp.transcriptor.util.UsuarioActual;

/**
 * Contrato con el PC con GPU. El worker se identifica con el encabezado X-Worker.
 * Sin Spring Security todavía: solo debe ser alcanzable por el túnel WireGuard.
 */
@RestController
@RequestMapping("/api/worker/trabajos")
@RequiredArgsConstructor
public class WorkerController {

    private static final String WORKER = UsuarioActual.ENCABEZADO_WORKER;

    private final TrabajoWorkerService trabajos;
    private final GrabacionService grabaciones;

    /** 200 con el trabajo, o 204 si no hay nada en cola. */
    @PostMapping("/reclamar")
    public ResponseEntity<TrabajoReclamadoResponse> reclamar(@RequestHeader(WORKER) String worker) {
        return trabajos.reclamar(worker)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Audio del trabajo, con su huella en X-Checksum-SHA256. Admite Range para reanudar descargas. */
    @GetMapping("/{id}/audio")
    public ResponseEntity<Resource> audio(@PathVariable Long id, @RequestHeader(WORKER) String worker) {
        String uuid = trabajos.uuidAudio(id, worker);
        return GrabacionController.Respuestas.audio(grabaciones.archivoAudio(uuid), ContentDisposition.attachment());
    }

    /** 409 si el trabajo ya no es de este worker (venció su plazo): debe abandonarlo. */
    @PutMapping("/{id}/latido")
    public LatidoResponse latido(@PathVariable Long id, @RequestHeader(WORKER) String worker,
                                 @Valid @RequestBody LatidoRequest request) {
        return trabajos.latido(id, worker, request);
    }

    /** transcript.json de merge.py. Enviarlo de nuevo no duplica datos. */
    @PutMapping("/{id}/resultados/transcripcion")
    public ResponseEntity<Void> transcripcion(@PathVariable Long id, @RequestHeader(WORKER) String worker,
                                              @Valid @RequestBody ResultadoTranscripcionRequest resultado) {
        trabajos.recibirTranscripcion(id, worker, resultado);
        return ResponseEntity.noContent().build();
    }

    /** Trabajos de IA: intervenciones, roles (sin nombres) y catálogos para el LLM. */
    @GetMapping("/{id}/contexto")
    public ContextoIaResponse contexto(@PathVariable Long id, @RequestHeader(WORKER) String worker) {
        return trabajos.contexto(id, worker);
    }

    /** Clasificaciones y redacciones del LLM. Enviarlo de nuevo no cambia nada. */
    @PutMapping("/{id}/resultados/analisis")
    public ResponseEntity<Void> analisis(@PathVariable Long id, @RequestHeader(WORKER) String worker,
                                         @Valid @RequestBody ResultadoAnalisisRequest resultado) {
        trabajos.recibirAnalisis(id, worker, resultado);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/falla")
    public ResponseEntity<Void> falla(@PathVariable Long id, @RequestHeader(WORKER) String worker,
                                      @Valid @RequestBody FallaRequest request) {
        trabajos.informarFalla(id, worker, request);
        return ResponseEntity.noContent().build();
    }
}
