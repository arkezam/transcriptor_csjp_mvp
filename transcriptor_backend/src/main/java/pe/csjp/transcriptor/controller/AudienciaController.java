package pe.csjp.transcriptor.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.request.AudienciaRequest;
import pe.csjp.transcriptor.dto.request.DatosManualesRequest;
import pe.csjp.transcriptor.dto.request.DatosVistaRequest;
import pe.csjp.transcriptor.dto.request.FiltroBandeja;
import pe.csjp.transcriptor.dto.response.AudienciaDetalleResponse;
import pe.csjp.transcriptor.dto.response.BandejaFilaResponse;
import pe.csjp.transcriptor.dto.response.ConteoEstadoResponse;
import pe.csjp.transcriptor.dto.response.PaginaResponse;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.service.AudienciaService;

/** Bandeja y ficha de la audiencia. */
@RestController
@RequestMapping("/api/audiencias")
@RequiredArgsConstructor
public class AudienciaController {

    private final AudienciaService servicio;

    @GetMapping
    public PaginaResponse<BandejaFilaResponse> bandeja(
            @RequestParam(required = false) EstadoAudiencia estado,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @PageableDefault(size = 50, sort = "fechaHora", direction = Sort.Direction.DESC) Pageable pageable) {
        return servicio.bandeja(new FiltroBandeja(estado, texto, desde, hasta), pageable);
    }

    @GetMapping("/cifras")
    public List<ConteoEstadoResponse> cifras() {
        return servicio.cifras();
    }

    @GetMapping("/{id}")
    public AudienciaDetalleResponse obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<AudienciaDetalleResponse> crear(@Valid @RequestBody AudienciaRequest request) {
        AudienciaDetalleResponse creada = servicio.crear(request);
        return ResponseEntity.created(URI.create("/api/audiencias/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    public AudienciaDetalleResponse actualizar(@PathVariable Long id, @Valid @RequestBody AudienciaRequest request) {
        return servicio.actualizar(id, request);
    }

    @PutMapping("/{id}/datos-vista")
    public AudienciaDetalleResponse datosVista(@PathVariable Long id, @Valid @RequestBody DatosVistaRequest request) {
        return servicio.actualizarDatosVista(id, request);
    }

    /** Hora de inicio, hora de cierre y nota al pie del acta. */
    @PutMapping("/{id}/datos-manuales")
    public AudienciaDetalleResponse datosManuales(@PathVariable Long id, @Valid @RequestBody DatosManualesRequest request) {
        return servicio.actualizarDatosManuales(id, request);
    }
}
