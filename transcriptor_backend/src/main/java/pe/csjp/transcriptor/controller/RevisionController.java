package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.request.DivisionRequest;
import pe.csjp.transcriptor.dto.request.IntervencionRequest;
import pe.csjp.transcriptor.dto.request.VozRequest;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.dto.response.TranscripcionResponse;
import pe.csjp.transcriptor.service.RevisionService;

/** Pantalla «Revisión»: voces, intervenciones y alertas. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RevisionController {

    private final RevisionService revision;

    @GetMapping("/audiencias/{id}/transcripcion")
    public TranscripcionResponse transcripcion(@PathVariable Long id) {
        return revision.transcripcion(id);
    }

    /** Al confirmar la última voz se clasifica por reglas. */
    @PutMapping("/audiencias/{id}/voces/{vozId}")
    public TranscripcionResponse voz(@PathVariable Long id, @PathVariable Long vozId, @RequestBody VozRequest request) {
        return revision.actualizarVoz(id, vozId, request);
    }

    /** Vuelve a clasificar por reglas lo que no se clasificó a mano (reemplaza lo que propuso la IA). */
    @PostMapping("/audiencias/{id}/clasificacion")
    public TranscripcionResponse clasificar(@PathVariable Long id) {
        return revision.clasificar(id);
    }

    @PutMapping("/intervenciones/{id}")
    public IntervencionResponse intervencion(@PathVariable Long id, @Valid @RequestBody IntervencionRequest request) {
        return revision.actualizarIntervencion(id, request);
    }

    @PostMapping("/intervenciones/{id}/division")
    public List<IntervencionResponse> dividir(@PathVariable Long id, @Valid @RequestBody DivisionRequest request) {
        return revision.dividir(id, request);
    }

    /** Une la intervención con la anterior. */
    @PostMapping("/intervenciones/{id}/union")
    public IntervencionResponse unir(@PathVariable Long id) {
        return revision.unirConAnterior(id);
    }

    @GetMapping("/audiencias/{id}/alertas")
    public List<AlertaResponse> alertas(@PathVariable Long id) {
        return revision.alertas(id);
    }

    /** Solo las de nivel REVISAR. */
    @PutMapping("/audiencias/{id}/alertas/{clave}/revisada")
    public ResponseEntity<Void> marcarRevisada(@PathVariable Long id, @PathVariable String clave) {
        revision.marcarRevisada(id, clave);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/audiencias/{id}/alertas/{clave}/revisada")
    public ResponseEntity<Void> desmarcarRevisada(@PathVariable Long id, @PathVariable String clave) {
        revision.desmarcarRevisada(id, clave);
        return ResponseEntity.noContent().build();
    }
}
