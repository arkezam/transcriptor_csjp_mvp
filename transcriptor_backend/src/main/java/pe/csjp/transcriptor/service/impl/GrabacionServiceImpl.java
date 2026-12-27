package pe.csjp.transcriptor.service.impl;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.dto.ArchivoAudio;
import pe.csjp.transcriptor.dto.response.GrabacionResponse;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoGrabacion;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.mapper.GrabacionMapper;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.GrabacionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.GrabacionService;

/** Transacciones cortas alrededor de la conversión, que corre fuera de transacción. */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrabacionServiceImpl implements GrabacionService {

    private static final List<EstadoGrabacion> EN_PREPARACION = List.of(EstadoGrabacion.RECIBIDA, EstadoGrabacion.PROCESANDO);

    private final AudienciaRepository audiencias;
    private final GrabacionRepository grabaciones;
    private final TrabajoTranscripcionRepository trabajos;
    private final AlmacenArchivos almacen;
    private final GrabacionMapper mapper;
    private final AuditoriaService auditoria;
    private final AppProperties props;
    private final DirectoriosTrabajo dirs;

    /** Evita que dos pedidos traigan a la vez el mismo audio del SFTP. */
    private final Map<String, Object> candados = new ConcurrentHashMap<>();

    @Override
    @Transactional
    public GrabacionResponse registrar(Long audienciaId, MultipartFile archivo) {
        Audiencia a = audiencias.findById(audienciaId)
                .orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + audienciaId));
        if (a.isValidada()) {
            throw new ConflictoException("El acta de esta audiencia ya está validada.");
        }
        if (grabaciones.existsByAudienciaIdAndEstadoIn(audienciaId, EN_PREPARACION)) {
            throw new ConflictoException("Ya hay una grabación de esta audiencia en preparación. Espera a que termine.");
        }
        if (!trabajos.findByAudienciaIdAndEstado(audienciaId, EstadoTrabajo.EN_PROCESO).isEmpty()) {
            throw new ConflictoException("El PC con GPU está procesando esta audiencia. Espera a que termine.");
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

        // Una grabación nueva reemplaza a la anterior: lo que esperaba en cola ya no sirve
        trabajos.findByAudienciaIdAndEstado(audienciaId, EstadoTrabajo.EN_COLA)
                .forEach(t -> t.setEstado(EstadoTrabajo.CANCELADO));

        g.setAudiencia(a);
        g.setNombreOriginal(nombre);
        g.setExtension(ext);
        g.setTipoContenido(archivo.getContentType());
        g.setTamanoBytes(archivo.getSize());
        g.setRutaLocal(destino.toString());
        g.setEstado(EstadoGrabacion.RECIBIDA);
        a.setEstado(EstadoAudiencia.PREPARANDO_AUDIO);
        grabaciones.save(g);
        auditoria.registrar("GRABACION_RECIBIDA", "Grabacion", g.getId(), nombre + " · " + archivo.getSize() + " bytes");
        return mapper.toResponse(g);
    }

    @Override
    @Transactional(readOnly = true)
    public GrabacionResponse obtener(String uuid) {
        return mapper.toResponse(buscar(uuid));
    }

    /** Sin transacción: traer el audio del SFTP puede tardar y no debe ocupar una conexión a la base. */
    @Override
    public ArchivoAudio archivoAudio(String uuid) {
        Grabacion g = buscar(uuid);
        if (g.getEstado() != EstadoGrabacion.ALMACENADA) {
            throw new ConflictoException("El audio aún no está disponible (" + g.getEstado().getEtiqueta() + ").");
        }
        FormatoAudio f = g.getFormatoAudio();
        String nombre = g.getUuid() + "." + f.extension();
        Path archivo = almacen.archivoLocal(g.getRutaAudio()).orElseGet(() -> copiaLocal(g.getRutaAudio(), nombre));
        if (!Files.isRegularFile(archivo)) {
            throw new ProcesamientoException("El audio no está en el almacén: " + g.getRutaAudio(), false);
        }
        return new ArchivoAudio(archivo, nombre, f.tipoContenido(), g.getSha256Audio());
    }

    @Override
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

    @Override
    @Transactional
    public void marcarAlmacenada(Long id, Conversion c) {
        Grabacion g = grabaciones.findById(id).orElseThrow();
        g.setDuracionOriginalSeg(c.duracionOriginalSeg());
        g.setSha256Original(c.sha256Original());
        g.setRutaAudio(c.rutaAudio());
        g.setFormatoAudio(c.formato());
        g.setTamanoAudioBytes(c.tamanoAudioBytes());
        g.setSha256Audio(c.sha256Audio());
        g.setDuracionAudioSeg(c.duracionAudioSeg());
        g.setRutaVideo(c.rutaVideo());
        g.setRutaLocal(null);
        g.setError(null);
        g.setEstado(EstadoGrabacion.ALMACENADA);
        g.setProcesadaEn(Instant.now());

        Audiencia a = g.getAudiencia();
        a.setEstado(EstadoAudiencia.EN_COLA);
        TrabajoTranscripcion t = new TrabajoTranscripcion();
        t.setAudiencia(a);
        t.setGrabacion(g);
        t.setTipo(TipoTrabajo.TRANSCRIPCION);
        trabajos.save(t);
        auditoria.registrar("AUDIO_ALMACENADO", "Grabacion", id, c.rutaAudio());
    }

    @Override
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

    @Override
    @Transactional
    public int liberarInterrumpidas() {
        return grabaciones.cambiarEstadoMasivo(EstadoGrabacion.PROCESANDO, EstadoGrabacion.RECIBIDA);
    }

    @Override
    public int limpiarCacheAudio() {
        Instant limite = Instant.now().minus(props.audio().cacheVigencia());
        int borrados = 0;
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(dirs.cache())) {
            for (Path p : archivos) {
                if (Files.isRegularFile(p) && Files.getLastModifiedTime(p).toInstant().isBefore(limite)) {
                    try {
                        Files.delete(p);
                        candados.remove(p.getFileName().toString());
                        borrados++;
                    } catch (IOException e) {
                        log.debug("No se pudo borrar {} (quizá se está enviando)", p);
                    }
                }
            }
        } catch (IOException e) {
            log.warn("No se pudo revisar la caché de audio", e);
        }
        return borrados;
    }

    // ---------- privados

    private Grabacion buscar(String uuid) {
        return grabaciones.findByUuid(uuid)
                .orElseThrow(() -> new NoEncontradoException("No existe la grabación " + uuid));
    }

    private Path copiaLocal(String ruta, String nombre) {
        Path destino = dirs.cache().resolve(nombre);
        synchronized (candados.computeIfAbsent(nombre, k -> new Object())) {
            try {
                if (Files.isRegularFile(destino)) {
                    Files.setLastModifiedTime(destino, FileTime.from(Instant.now()));
                    return destino;
                }
                Path tmp = destino.resolveSibling(nombre + ".part");
                try (OutputStream out = Files.newOutputStream(tmp)) {
                    almacen.leer(ruta, out);
                }
                Files.move(tmp, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return destino;
            } catch (IOException e) {
                throw new ProcesamientoException("No se pudo traer el audio del almacén.", e, true);
            }
        }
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
        // Solo el nombre, sin carpetas. Sin Path.of: en Windows falla con caracteres como ':'
        String n = original == null ? "" : original.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
        return n.isEmpty() ? "grabacion" : (n.length() > 255 ? n.substring(n.length() - 255) : n);
    }

    private static String extension(String nombre) {
        int i = nombre.lastIndexOf('.');
        return i < 0 ? "" : nombre.substring(i + 1).toLowerCase(Locale.ROOT);
    }
}
