package pe.csjp.transcriptor.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.dto.acta.MarcadorResponse;
import pe.csjp.transcriptor.dto.acta.PlantillaResponse;
import pe.csjp.transcriptor.service.PlantillaService;

import java.util.List;

/** Plantilla Word del acta. Relatoría la descarga, la ajusta en Word y la vuelve a subir. */
@RestController
@RequestMapping("/api/plantillas")
@RequiredArgsConstructor
public class PlantillaController {

    private final PlantillaService plantillas;

    @GetMapping
    public List<PlantillaResponse> listar() {
        return plantillas.listar();
    }

    @GetMapping("/marcadores")
    public List<MarcadorResponse> marcadores() {
        return plantillas.marcadores();
    }

    @GetMapping("/{salaId}/archivo")
    public ResponseEntity<byte[]> descargar(@PathVariable Long salaId) {
        return ActaController.descarga(plantillas.descargar(salaId));
    }

    @PostMapping(path = "/{salaId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PlantillaResponse subir(@PathVariable Long salaId, @RequestParam("archivo") MultipartFile archivo) {
        return plantillas.subir(salaId, archivo);
    }

    @PostMapping("/{salaId}/restauracion")
    public PlantillaResponse restaurar(@PathVariable Long salaId) {
        return plantillas.restaurar(salaId);
    }
}
