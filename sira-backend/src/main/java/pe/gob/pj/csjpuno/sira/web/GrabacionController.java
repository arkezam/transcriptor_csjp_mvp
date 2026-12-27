package pe.gob.pj.csjpuno.sira.web;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import pe.gob.pj.csjpuno.sira.almacen.AlmacenArchivos;
import pe.gob.pj.csjpuno.sira.dominio.Grabacion;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoGrabacion;
import pe.gob.pj.csjpuno.sira.error.SolicitudInvalidaException;
import pe.gob.pj.csjpuno.sira.servicio.GrabacionService;
import pe.gob.pj.csjpuno.sira.web.dto.GrabacionResponse;

@RestController
@RequestMapping("/api/grabaciones")
@RequiredArgsConstructor
public class GrabacionController {

    private final GrabacionService grabaciones;
    private final AlmacenArchivos almacen;

    @GetMapping("/{uuid}")
    public GrabacionResponse obtener(@PathVariable String uuid) {
        return grabaciones.obtener(uuid);
    }

    /** Audio de trabajo, para el worker o para escuchar en el portal. Incluye la huella para verificarlo. */
    @GetMapping("/{uuid}/audio")
    public ResponseEntity<StreamingResponseBody> audio(@PathVariable String uuid) {
        Grabacion g = grabaciones.buscar(uuid);
        if (g.getEstado() != EstadoGrabacion.ALMACENADA) {
            throw new SolicitudInvalidaException("El audio aún no está disponible (estado " + g.getEstado() + ").");
        }
        String ruta = g.getRutaAudio();
        StreamingResponseBody cuerpo = salida -> almacen.leer(ruta, salida);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(g.getFormatoAudio().tipoContenido()))
                .contentLength(g.getTamanoAudioBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(g.getUuid() + "." + g.getFormatoAudio().extension()).build().toString())
                .header("X-Checksum-SHA256", g.getSha256Audio())
                .body(cuerpo);
    }
}
