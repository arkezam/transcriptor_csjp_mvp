package pe.gob.pj.csjpuno.sira.servicio;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.pj.csjpuno.sira.config.AppProperties;
import pe.gob.pj.csjpuno.sira.config.DirectoriosTrabajo;
import pe.gob.pj.csjpuno.sira.dominio.Audiencia;
import pe.gob.pj.csjpuno.sira.dominio.Grabacion;
import pe.gob.pj.csjpuno.sira.dominio.TrabajoTranscripcion;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoAudiencia;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoGrabacion;
import pe.gob.pj.csjpuno.sira.dominio.enums.FormatoAudio;
import pe.gob.pj.csjpuno.sira.error.NoEncontradoException;
import pe.gob.pj.csjpuno.sira.error.ProcesamientoException;
import pe.gob.pj.csjpuno.sira.error.SolicitudInvalidaException;
import pe.gob.pj.csjpuno.sira.repositorio.AudienciaRepository;
import pe.gob.pj.csjpuno.sira.repositorio.GrabacionRepository;
import pe.gob.pj.csjpuno.sira.repositorio.TrabajoTranscripcionRepository;
import pe.gob.pj.csjpuno.sira.web.dto.GrabacionResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/** Transacciones cortas alrededor de la conversión, que corre fuera de transacción. */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrabacionService {

    private final AudienciaRepository audiencias;
    private final GrabacionRepository grabaciones;
    private final TrabajoTranscripcionRepository trabajos;
    private final AuditoriaService auditoria;
    private final AppProperties props;
    private final DirectoriosTrabajo dirs;

    public record Pendiente(Long id, String uuid, Path rutaLocal, String extension, Instant creadoEn) {
    }

    public record Resultado(double duracionOriginalSeg, String sha256Original, String rutaAudio,
                            FormatoAudio formato, long tamanoAudioBytes, String sha256Audio,
                            double duracionAudioSeg, String rutaVideo) {
    }

    @Transactional
    public GrabacionResponse registrar(Long audienciaId, MultipartFile archivo) {
        Audiencia a = audiencias.findById(audienciaId)
                .orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + audienciaId));
        if (a.getEstado() == EstadoAudiencia.VALIDADA) {
            throw new SolicitudInvalidaException("La audiencia ya tiene el acta validada.");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new SolicitudInvalidaException("No se recibió ningún archivo.");
        }
        String nombre = nombreSeguro(archivo.getOriginalFilename());
        String ext = extension(nombre);
        if (!props.subida().extensiones().contains(ext)) {
            throw new SolicitudInvalidaException("Formato no admitido: ." + ext + ". Se aceptan " + props.subida().extensiones() + ".");
        }

        Grabacion g = new Grabacion();
        Path destino = dirs.entrantes().resolve(g.getUuid() + "." + ext);
        try {
            // Con File (no Path) Tomcat mueve el temporal en vez de copiarlo
            archivo.transferTo(destino.toFile());
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo guardar el archivo recibido.", e, false);
        }
        borrarSiNoConfirma(destino);

        g.setAudiencia(a);
        g.setNombreOriginal(nombre);
        g.setExtension(ext);
        g.setTipoContenido(archivo.getContentType());
        g.setTamanoBytes(archivo.getSize());
        g.setRutaLocal(destino.toString());
        g.setEstado(EstadoGrabacion.RECIBIDA);
        a.setEstado(EstadoAudiencia.PROCESANDO_GRABACION);
        grabaciones.save(g);
        auditoria.registrar("GRABACION_RECIBIDA", "Grabacion", g.getId(), nombre + " · " + archivo.getSize() + " bytes");
        return GrabacionResponse.de(g);
    }

    @Transactional(readOnly = true)
    public GrabacionResponse obtener(String uuid) {
        return GrabacionResponse.de(buscar(uuid));
    }

    @Transactional(readOnly = true)
    public Grabacion buscar(String uuid) {
        return grabaciones.findByUuid(uuid)
                .orElseThrow(() -> new NoEncontradoException("No existe la grabación " + uuid));
    }

    /** Toma la siguiente grabación en cola, si nadie la tomó antes. */
    @Transactional
    public Optional<Pendiente> reclamarSiguiente() {
        Optional<Grabacion> siguiente = grabaciones.findFirstByEstadoOrderByIdAsc(EstadoGrabacion.RECIBIDA);
        if (siguiente.isEmpty()) {
            return Optional.empty();
        }
        Grabacion g = siguiente.get();
        Pendiente p = new Pendiente(g.getId(), g.getUuid(), Path.of(g.getRutaLocal()), g.getExtension(), g.getCreadoEn());
        boolean obtenida = grabaciones.reclamar(g.getId(), EstadoGrabacion.RECIBIDA, EstadoGrabacion.PROCESANDO) == 1;
        return obtenida ? Optional.of(p) : Optional.empty();
    }

    @Transactional
    public void marcarAlmacenada(Long id, Resultado r) {
        Grabacion g = grabaciones.findById(id).orElseThrow();
        g.setDuracionOriginalSeg(r.duracionOriginalSeg());
        g.setSha256Original(r.sha256Original());
        g.setRutaAudio(r.rutaAudio());
        g.setFormatoAudio(r.formato());
        g.setTamanoAudioBytes(r.tamanoAudioBytes());
        g.setSha256Audio(r.sha256Audio());
        g.setDuracionAudioSeg(r.duracionAudioSeg());
        g.setRutaVideo(r.rutaVideo());
        g.setRutaLocal(null);
        g.setError(null);
        g.setEstado(EstadoGrabacion.ALMACENADA);
        g.setProcesadaEn(Instant.now());

        Audiencia a = g.getAudiencia();
        a.setEstado(EstadoAudiencia.EN_TRANSCRIPCION);
        TrabajoTranscripcion t = new TrabajoTranscripcion();
        t.setAudiencia(a);
        t.setGrabacion(g);
        trabajos.save(t);
        auditoria.registrar("AUDIO_ALMACENADO", "Grabacion", id, r.rutaAudio());
    }

    @Transactional
    public void marcarFallo(Long id, String mensaje, boolean reintentable) {
        Grabacion g = grabaciones.findById(id).orElseThrow();
        String error = mensaje == null ? "Error desconocido" : mensaje.length() > 1000 ? mensaje.substring(0, 1000) : mensaje;
        g.setError(error);
        if (reintentable && g.getIntentos() < props.procesador().maxIntentos()) {
            g.setEstado(EstadoGrabacion.RECIBIDA);
        } else {
            g.setEstado(EstadoGrabacion.ERROR);
            g.getAudiencia().setEstado(EstadoAudiencia.ERROR);
            auditoria.registrar("GRABACION_ERROR", "Grabacion", id, error);
        }
    }

    @Transactional
    public int liberarInterrumpidas() {
        return grabaciones.cambiarEstadoMasivo(EstadoGrabacion.PROCESANDO, EstadoGrabacion.RECIBIDA);
    }

    /** Si la transacción no se confirma, el archivo recibido no queda huérfano. */
    private static void borrarSiNoConfirma(Path archivo) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado != STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(archivo);
                    } catch (IOException e) {
                        log.warn("No se pudo borrar {}", archivo);
                    }
                }
            }
        });
    }

    private static String nombreSeguro(String original) {
        String n = original == null ? "" : Path.of(original.replace('\\', '/')).getFileName().toString();
        n = n.replaceAll("[\\p{Cntrl}]", "").trim();
        return n.isEmpty() ? "grabacion" : (n.length() > 255 ? n.substring(n.length() - 255) : n);
    }

    private static String extension(String nombre) {
        int i = nombre.lastIndexOf('.');
        return i < 0 ? "" : nombre.substring(i + 1).toLowerCase(Locale.ROOT);
    }
}
