package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.acta.ActaResponse;
import pe.csjp.transcriptor.dto.acta.ActaVersionResponse;
import pe.csjp.transcriptor.dto.acta.ArchivoDescarga;
import pe.csjp.transcriptor.dto.acta.FormatoActa;
import pe.csjp.transcriptor.dto.request.ReaperturaRequest;
import pe.csjp.transcriptor.dto.request.ValidacionRequest;
import pe.csjp.transcriptor.dto.request.VersionRequest;
import pe.csjp.transcriptor.service.ActaService;

import java.nio.charset.StandardCharsets;

/** Pantalla «Acta»: vista previa, versiones, validación y descarga en Word o PDF. */
@RestController
@RequestMapping("/api/audiencias/{id}/acta")
@RequiredArgsConstructor
public class ActaController {

    private final ActaService acta;

    @GetMapping
    public ActaResponse obtener(@PathVariable Long id) {
        return acta.obtener(id);
    }

    @PostMapping("/versiones")
    @ResponseStatus(HttpStatus.CREATED)
    public ActaVersionResponse guardarVersion(@PathVariable Long id, @Valid @RequestBody(required = false) VersionRequest request) {
        return acta.guardarVersion(id, request);
    }

    @PostMapping("/validacion")
    public ActaResponse validar(@PathVariable Long id, @Valid @RequestBody ValidacionRequest request) {
        return acta.validar(id, request);
    }

    @PostMapping("/reapertura")
    public ActaResponse reabrir(@PathVariable Long id, @Valid @RequestBody ReaperturaRequest request) {
        return acta.reabrir(id, request);
    }

    /** El acta vigente: la validada o, si no lo está, el borrador al día con la marca de borrador. */
    @GetMapping("/documento")
    public ResponseEntity<byte[]> documento(@PathVariable Long id, @RequestParam(defaultValue = "docx") String formato) {
        return descarga(acta.documento(id, null, FormatoActa.de(formato)));
    }

    @GetMapping("/versiones/{numero}/documento")
    public ResponseEntity<byte[]> documentoVersion(@PathVariable Long id, @PathVariable int numero,
                                                   @RequestParam(defaultValue = "docx") String formato) {
        return descarga(acta.documento(id, numero, FormatoActa.de(formato)));
    }

    static ResponseEntity<byte[]> descarga(ArchivoDescarga a) {
        return ResponseEntity.ok()
                .contentType(a.tipo())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.nombre(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(a.contenido());
    }
}
