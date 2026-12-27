package pe.csjp.transcriptor.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.service.ImportacionAgendaService;
import pe.csjp.transcriptor.service.ImportacionAgendaService.ArchivoPdf;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/agenda")
@RequiredArgsConstructor
public class AgendaController {

    /** Las planillas pesan alrededor de 1 MB; un lote razonable es una semana de vistas. */
    private static final int MAX_ARCHIVOS = 20;
    private static final long MAX_BYTES = 25L * 1024 * 1024;

    private final ImportacionAgendaService servicio;

    /**
     * Importa uno o varios PDF de la intranet del mismo día o de varios (programación de vistas,
     * agenda, cuadro de vistas, relación de audiencias). Con simular=true solo dice qué haría.
     */
    @PostMapping(path = "/importar-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportacionAgendaResponse importarPdf(@RequestParam("archivos") List<MultipartFile> archivos,
                                                 @RequestParam(defaultValue = "false") boolean simular) {
        if (archivos.size() > MAX_ARCHIVOS) {
            throw new SolicitudInvalidaException("Sube hasta " + MAX_ARCHIVOS + " PDF a la vez.");
        }
        List<ArchivoPdf> pdfs = new ArrayList<>();
        for (MultipartFile f : archivos) {
            if (f.getSize() > MAX_BYTES) {
                throw new SolicitudInvalidaException(f.getOriginalFilename() + " pesa más de 25 MB: no parece una planilla.");
            }
            try {
                pdfs.add(new ArchivoPdf(f.getOriginalFilename() == null ? "archivo.pdf" : f.getOriginalFilename(), f.getBytes()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return servicio.importar(pdfs, simular);
    }
}
