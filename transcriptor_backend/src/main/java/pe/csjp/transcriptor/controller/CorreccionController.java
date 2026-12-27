package pe.csjp.transcriptor.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.response.CorreccionResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.service.CorreccionService;

/** Corrección de la transcripción con los nombres de la audiencia y el glosario. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CorreccionController {

    private final CorreccionService correccion;

    /** Vuelve a corregir la audiencia con el glosario actual. */
    @PostMapping("/audiencias/{id}/correccion")
    public CorreccionResponse corregir(@PathVariable Long id) {
        return correccion.corregirAudiencia(id);
    }

    /** Deshace una corrección: vuelve lo que transcribió el modelo. */
    @DeleteMapping("/intervenciones/{id}/correcciones/{grupo}")
    public IntervencionResponse deshacer(@PathVariable Long id, @PathVariable int grupo) {
        return correccion.deshacer(id, grupo);
    }
}
