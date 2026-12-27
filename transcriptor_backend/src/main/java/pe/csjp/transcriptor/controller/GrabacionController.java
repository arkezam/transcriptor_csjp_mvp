package pe.csjp.transcriptor.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.dto.ArchivoAudio;
import pe.csjp.transcriptor.dto.response.GrabacionResponse;
import pe.csjp.transcriptor.service.GrabacionService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GrabacionController {

    private final GrabacionService servicio;

    /** Sube el video de Meet. Responde 202: la conversión sigue en segundo plano. */
    @PostMapping(path = "/audiencias/{audienciaId}/grabaciones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GrabacionResponse> subir(@PathVariable Long audienciaId, @RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.accepted().body(servicio.registrar(audienciaId, archivo));
    }

    @GetMapping("/grabaciones/{uuid}")
    public GrabacionResponse obtener(@PathVariable String uuid) {
        return servicio.obtener(uuid);
    }

    /** Audio para el reproductor del portal. Admite rangos (Range): se puede saltar a cualquier minuto. */
    @GetMapping("/grabaciones/{uuid}/audio")
    public ResponseEntity<Resource> audio(@PathVariable String uuid) {
        return Respuestas.audio(servicio.archivoAudio(uuid), ContentDisposition.inline());
    }

    /** Arma la respuesta de un audio. Spring responde 206 si el pedido trae Range. */
    static final class Respuestas {

        private Respuestas() {
        }

        static ResponseEntity<Resource> audio(ArchivoAudio a, ContentDisposition.Builder disposicion) {
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(a.tipoContenido()))
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.filename(a.nombre()).build().toString())
                    .header("X-Checksum-SHA256", a.sha256())
                    .body(new FileSystemResource(a.archivo()));
        }
    }
}
