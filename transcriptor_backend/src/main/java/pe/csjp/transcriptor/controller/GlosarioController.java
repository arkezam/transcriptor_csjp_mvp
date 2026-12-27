package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.request.GlosarioRequest;
import pe.csjp.transcriptor.dto.response.GlosarioResponse;
import pe.csjp.transcriptor.service.GlosarioService;

/** Glosario de Relatoría para corregir la transcripción. */
@RestController
@RequestMapping("/api/glosario")
@RequiredArgsConstructor
public class GlosarioController {

    private final GlosarioService glosario;

    @GetMapping
    public List<GlosarioResponse> listar() {
        return glosario.listar();
    }

    @PostMapping
    public ResponseEntity<GlosarioResponse> crear(@Valid @RequestBody GlosarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(glosario.crear(request));
    }

    @PutMapping("/{id}")
    public GlosarioResponse actualizar(@PathVariable Long id, @Valid @RequestBody GlosarioRequest request) {
        return glosario.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        glosario.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
