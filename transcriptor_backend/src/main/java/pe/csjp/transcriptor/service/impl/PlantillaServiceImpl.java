package pe.csjp.transcriptor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.dto.acta.ArchivoDescarga;
import pe.csjp.transcriptor.dto.acta.FormatoActa;
import pe.csjp.transcriptor.dto.acta.MarcadorResponse;
import pe.csjp.transcriptor.dto.acta.PlantillaResponse;
import pe.csjp.transcriptor.entity.Plantilla;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.integration.word.GeneradorWord;
import pe.csjp.transcriptor.integration.word.PlantillaWordPorDefecto;
import pe.csjp.transcriptor.repository.PlantillaRepository;
import pe.csjp.transcriptor.repository.SalaRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.PlantillaService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlantillaServiceImpl implements PlantillaService {

    private static final String DE_FABRICA = "Plantilla de fábrica";

    private final PlantillaRepository plantillas;
    private final SalaRepository salas;
    private final AlmacenArchivos almacen;
    private final GeneradorWord generador;
    private final PlantillaWordPorDefecto porDefecto;
    private final DirectoriosTrabajo dirs;
    private final AuditoriaService auditoria;
    private final AppProperties props;

    @Override
    @Transactional(readOnly = true)
    public List<PlantillaResponse> listar() {
        return salas.findAll().stream().map(s -> plantillas.findFirstBySalaIdAndActivaTrueOrderByNumeroVersionDesc(s.getId())
                        .map(p -> new PlantillaResponse(s.getId(), s.getNombre(), p.getNombre(), p.getNumeroVersion(), p.getCreadoEn()))
                        .orElse(new PlantillaResponse(s.getId(), s.getNombre(), DE_FABRICA, null, null)))
                .toList();
    }

    @Override
    public List<MarcadorResponse> marcadores() {
        return GeneradorWord.MARCADORES.entrySet().stream()
                .map(e -> new MarcadorResponse("${" + e.getKey() + "}", e.getValue())).toList();
    }

    @Override
    @Transactional
    public byte[] contenido(Long salaId) {
        Plantilla p = plantillas.findFirstBySalaIdAndActivaTrueOrderByNumeroVersionDesc(salaId)
                .orElseGet(() -> guardar(sala(salaId), porDefecto.crear(), DE_FABRICA));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        almacen.leer(p.getRutaArchivo(), out);
        return out.toByteArray();
    }

    @Override
    @Transactional
    public ArchivoDescarga descargar(Long salaId) {
        Sala s = sala(salaId);
        byte[] docx = contenido(salaId);
        int n = plantillas.findFirstBySalaIdAndActivaTrueOrderByNumeroVersionDesc(salaId).map(Plantilla::getNumeroVersion).orElse(1);
        auditoria.registrar("PLANTILLA_DESCARGADA", "Sala", salaId, "versión " + n);
        return new ArchivoDescarga("Plantilla acta " + s.getNombre() + " v" + n + ".docx", FormatoActa.DOCX.tipo(), docx);
    }

    @Override
    @Transactional
    public PlantillaResponse subir(Long salaId, MultipartFile archivo) {
        Sala s = sala(salaId);
        String nombre = archivo.getOriginalFilename() == null ? "plantilla.docx" : Path.of(archivo.getOriginalFilename()).getFileName().toString();
        if (archivo.isEmpty() || !nombre.toLowerCase(Locale.ROOT).endsWith(".docx")) {
            throw new SolicitudInvalidaException("Sube un documento Word .docx (no .doc ni .dotx).");
        }
        if (archivo.getSize() > props.acta().tamanoMaximoPlantilla().toBytes()) {
            throw new SolicitudInvalidaException("La plantilla supera " + props.acta().tamanoMaximoPlantilla()
                    + ". Reduce el tamaño de las imágenes del membrete.");
        }
        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo leer la plantilla recibida.", e, true);
        }
        generador.verificarPlantilla(bytes);
        Plantilla p = guardar(s, bytes, nombre.length() > 150 ? nombre.substring(0, 150) : nombre);
        auditoria.registrar("PLANTILLA_SUBIDA", "Sala", salaId, "versión " + p.getNumeroVersion() + ": " + p.getNombre());
        return new PlantillaResponse(s.getId(), s.getNombre(), p.getNombre(), p.getNumeroVersion(), p.getCreadoEn());
    }

    @Override
    @Transactional
    public PlantillaResponse restaurar(Long salaId) {
        Sala s = sala(salaId);
        Plantilla p = guardar(s, porDefecto.crear(), DE_FABRICA);
        auditoria.registrar("PLANTILLA_RESTAURADA", "Sala", salaId, "versión " + p.getNumeroVersion());
        return new PlantillaResponse(s.getId(), s.getNombre(), p.getNombre(), p.getNumeroVersion(), p.getCreadoEn());
    }

    /** Nueva versión activa; las anteriores quedan guardadas pero inactivas. */
    private Plantilla guardar(Sala s, byte[] docx, String nombre) {
        int n = plantillas.findFirstBySalaIdOrderByNumeroVersionDesc(s.getId()).map(Plantilla::getNumeroVersion).orElse(0) + 1;
        Path tmp = null;
        try {
            tmp = Files.createTempFile(dirs.temporal(), "plantilla-", ".docx");
            Files.write(tmp, docx);
            String ruta = almacen.guardar(tmp, "plantillas/sala-" + s.getId() + "/acta-v" + n + ".docx");
            plantillas.findBySalaIdAndActivaTrue(s.getId()).forEach(x -> x.setActiva(false));
            Plantilla p = new Plantilla();
            p.setSala(s);
            p.setNombre(nombre);
            p.setRutaArchivo(ruta);
            p.setNumeroVersion(n);
            p.setActiva(true);
            log.info("Plantilla del acta de {}: versión {} ({})", s.getNombre(), n, nombre);
            return plantillas.saveAndFlush(p);
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo guardar la plantilla.", e, true);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException e) {
                    log.warn("No se pudo borrar {}", tmp);
                }
            }
        }
    }

    private Sala sala(Long id) {
        return salas.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la sala " + id));
    }
}
