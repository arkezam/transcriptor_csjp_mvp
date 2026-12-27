package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.request.RedaccionIaRequest;
import pe.csjp.transcriptor.dto.response.TrabajoResponse;
import pe.csjp.transcriptor.service.AnalisisIaService;

/** Pide trabajos al LLM del PC con GPU. Responden 202: el resultado llega cuando el worker termina. */
@RestController
@RequestMapping("/api/audiencias/{id}")
@RequiredArgsConstructor
public class AnalisisIaController {

    private final AnalisisIaService analisisIa;

    /** Clasificación y redacción de toda la audiencia. */
    @PostMapping("/analisis-ia")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TrabajoResponse analizar(@PathVariable Long id) {
        return analisisIa.encolarAnalisis(id);
    }

    /** Solo redactar. Sin cuerpo o con lista vacía: todos los resúmenes e informes pendientes. */
    @PostMapping("/redaccion-ia")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TrabajoResponse redactar(@PathVariable Long id, @Valid @RequestBody(required = false) RedaccionIaRequest request) {
        return analisisIa.encolarRedaccion(id, request);
    }
}
