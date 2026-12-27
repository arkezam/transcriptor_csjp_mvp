package pe.gob.pj.csjpuno.sira.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.pj.csjpuno.sira.servicio.AudienciaService;
import pe.gob.pj.csjpuno.sira.servicio.GrabacionService;
import pe.gob.pj.csjpuno.sira.web.dto.AudienciaRequest;
import pe.gob.pj.csjpuno.sira.web.dto.AudienciaResponse;
import pe.gob.pj.csjpuno.sira.web.dto.GrabacionResponse;

import java.net.URI;

@RestController
@RequestMapping("/api/audiencias")
@RequiredArgsConstructor
public class AudienciaController {

    private final AudienciaService audiencias;
    private final GrabacionService grabaciones;

    @PostMapping
    public ResponseEntity<AudienciaResponse> crear(@Valid @RequestBody AudienciaRequest r) {
        AudienciaResponse a = audiencias.crear(r);
        return ResponseEntity.created(URI.create("/api/audiencias/" + a.id())).body(a);
    }

    @GetMapping("/{id}")
    public AudienciaResponse obtener(@PathVariable Long id) {
        return audiencias.obtener(id);
    }

    /** Recibe el video de Meet. Responde 202: la conversión sigue en segundo plano. */
    @PostMapping(path = "/{id}/grabaciones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GrabacionResponse> subir(@PathVariable Long id, @RequestParam("archivo") MultipartFile archivo) {
        GrabacionResponse g = grabaciones.registrar(id, archivo);
        return ResponseEntity.accepted().location(URI.create("/api/grabaciones/" + g.uuid())).body(g);
    }
}
