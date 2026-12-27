package pe.csjp.transcriptor.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse;
import pe.csjp.transcriptor.dto.worker.FallaRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.dto.worker.LatidoRequest;
import pe.csjp.transcriptor.dto.worker.LatidoResponse;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest;
import pe.csjp.transcriptor.dto.worker.TrabajoReclamadoResponse;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.PasoPipeline;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AnalisisIaService;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.CorreccionService;
import pe.csjp.transcriptor.service.TrabajoWorkerService;
import pe.csjp.transcriptor.service.TranscripcionService;
import pe.csjp.transcriptor.util.RangoHablantes;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrabajoWorkerServiceImpl implements TrabajoWorkerService {

    private static final String ENTIDAD = "TrabajoTranscripcion";

    private final TrabajoTranscripcionRepository trabajos;
    private final TranscripcionService transcripcion;
    private final AnalisisIaService analisisIa;
    private final AuditoriaService auditoria;
    private final CorreccionService correccion;
    private final AppProperties props;

    @Override
    @Transactional
    public Optional<TrabajoReclamadoResponse> reclamar(String worker) {
        Optional<Long> id = trabajos.bloquearSiguienteEnCola();
        if (id.isEmpty()) {
            return Optional.empty();
        }
        TrabajoTranscripcion t = trabajos.findById(id.get()).orElseThrow();
        Instant ahora = Instant.now();
        t.setEstado(EstadoTrabajo.EN_PROCESO);
        t.setWorker(worker);
        t.setIntentos(t.getIntentos() + 1);
        t.setIniciadoEn(ahora);
        t.setPlazoHasta(ahora.plus(props.worker().plazo()));
        t.setPaso(null);
        t.setAvance(0);
        t.setError(null);
        // La redacción de unas pocas intervenciones no cambia el estado: Relatoría sigue revisando
        switch (t.getTipo()) {
            case TRANSCRIPCION -> t.getAudiencia().setEstado(EstadoAudiencia.TRANSCRIBIENDO);
            case ANALISIS_IA -> t.getAudiencia().setEstado(EstadoAudiencia.ANALIZANDO);
            case REDACCION -> { }
        }
        auditoria.registrar("TRABAJO_RECLAMADO", ENTIDAD, t.getId(), t.getTipo() + ", intento " + t.getIntentos());
        return Optional.of(respuesta(t));
    }

    @Override
    @Transactional(readOnly = true)
    public String uuidAudio(Long trabajoId, String worker) {
        Grabacion g = propio(trabajoId, worker).getGrabacion();
        if (g == null) {
            throw new SolicitudInvalidaException("El trabajo " + trabajoId + " no lleva audio.");
        }
        return g.getUuid();
    }

    @Override
    @Transactional
    public LatidoResponse latido(Long trabajoId, String worker, LatidoRequest r) {
        TrabajoTranscripcion t = propio(trabajoId, worker);
        if (r.paso() != null) {
            t.setPaso(r.paso());
        }
        if (r.avance() != null) {
            t.setAvance(r.avance());
        }
        t.setPlazoHasta(Instant.now().plus(props.worker().plazo()));
        return new LatidoResponse(t.getPlazoHasta());
    }

    @Override
    @Transactional
    public void recibirTranscripcion(Long trabajoId, String worker, ResultadoTranscripcionRequest r) {
        TrabajoTranscripcion t = trabajos.findById(trabajoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el trabajo " + trabajoId));
        if (t.getEstado() == EstadoTrabajo.TERMINADO && worker.equals(t.getWorker())) {
            log.info("Trabajo {}: resultado repetido, ya estaba guardado", trabajoId);
            return;
        }
        t = propio(trabajoId, worker);
        if (t.getTipo() != TipoTrabajo.TRANSCRIPCION) {
            throw new SolicitudInvalidaException("El trabajo " + trabajoId + " no es de transcripción.");
        }
        Audiencia a = t.getAudiencia();
        transcripcion.reemplazar(a, r);

        Grabacion g = t.getGrabacion();
        if (g != null && g.getDuracionAudioSeg() != null && a.getDuracionTranscripcionSeg() != null
                && Math.abs(g.getDuracionAudioSeg() - a.getDuracionTranscripcionSeg()) > props.audio().toleranciaDuracionSeg()) {
            log.warn("Trabajo {}: el audio dura {} s y la transcripción {} s", trabajoId,
                    g.getDuracionAudioSeg(), a.getDuracionTranscripcionSeg());
        }

        t.setEstado(EstadoTrabajo.TERMINADO);
        t.setPaso(PasoPipeline.UNION);
        t.setAvance(100);
        t.setTerminadoEn(Instant.now());
        t.setPlazoHasta(null);
        a.setEstado(EstadoAudiencia.POR_IDENTIFICAR);
        auditoria.registrar("TRANSCRIPCION_RECIBIDA", "Audiencia", a.getId(),
                r.utterances().size() + " intervenciones · " + a.getModeloAsr());
    }

    @Override
    @Transactional(readOnly = true)
    public ContextoIaResponse contexto(Long trabajoId, String worker) {
        TrabajoTranscripcion t = propio(trabajoId, worker);
        exigirIa(t);
        return analisisIa.contexto(t);
    }

    @Override
    @Transactional
    public void recibirAnalisis(Long trabajoId, String worker, ResultadoAnalisisRequest r) {
        TrabajoTranscripcion t = trabajos.findById(trabajoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el trabajo " + trabajoId));
        if (t.getEstado() == EstadoTrabajo.TERMINADO && worker.equals(t.getWorker())) {
            log.info("Trabajo {}: resultado repetido, ya estaba guardado", trabajoId);
            return;
        }
        t = propio(trabajoId, worker);
        exigirIa(t);
        analisisIa.aplicar(t, r);
        t.setEstado(EstadoTrabajo.TERMINADO);
        t.setPaso(t.getTipo() == TipoTrabajo.ANALISIS_IA ? PasoPipeline.CLASIFICACION : PasoPipeline.REDACCION);
        t.setAvance(100);
        t.setTerminadoEn(Instant.now());
        t.setPlazoHasta(null);
    }

    @Override
    @Transactional
    public void informarFalla(Long trabajoId, String worker, FallaRequest r) {
        TrabajoTranscripcion t = propio(trabajoId, worker);
        registrarFalla(t, r.paso(), r.mensaje(), r.reintentable());
    }

    @Override
    @Transactional
    public int vencerPlazos() {
        List<TrabajoTranscripcion> vencidos = trabajos.findByEstadoAndPlazoHastaBefore(EstadoTrabajo.EN_PROCESO, Instant.now());
        for (TrabajoTranscripcion t : vencidos) {
            log.warn("Trabajo {}: venció el plazo de {} sin latido", t.getId(), t.getWorker());
            registrarFalla(t, t.getPaso(), "Venció el plazo sin latido del worker " + t.getWorker() + ".", true);
        }
        return vencidos.size();
    }

    // ---------- privados

    /** El trabajo debe seguir en proceso y asignado a este worker; si no, el worker debe abandonarlo. */
    private TrabajoTranscripcion propio(Long trabajoId, String worker) {
        TrabajoTranscripcion t = trabajos.findById(trabajoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el trabajo " + trabajoId));
        if (t.getEstado() != EstadoTrabajo.EN_PROCESO || !worker.equals(t.getWorker())) {
            throw new ConflictoException("El trabajo " + trabajoId + " ya no está asignado a " + worker + ": abandónalo.");
        }
        return t;
    }

    private void registrarFalla(TrabajoTranscripcion t, PasoPipeline paso, String mensaje, boolean reintentable) {
        t.setError(mensaje == null ? null : mensaje.length() > 2000 ? mensaje.substring(0, 2000) : mensaje);
        t.setPaso(paso);
        t.setPlazoHasta(null);
        Audiencia a = t.getAudiencia();
        if (reintentable && t.getIntentos() < props.worker().maxIntentos()) {
            t.setEstado(EstadoTrabajo.EN_COLA);
            a.setEstado(switch (t.getTipo()) {
                case TRANSCRIPCION -> EstadoAudiencia.EN_COLA;
                case ANALISIS_IA -> estadoSinIa(a);
                case REDACCION -> a.getEstado();
            });
            auditoria.registrar("TRABAJO_REENCOLADO", ENTIDAD, t.getId(), t.getError());
            return;
        }
        t.setEstado(EstadoTrabajo.FALLIDO);
        t.setTerminadoEn(Instant.now());
        // Si falla la IA, la transcripción y la clasificación por reglas siguen sirviendo
        a.setEstado(switch (t.getTipo()) {
            case TRANSCRIPCION -> EstadoAudiencia.ERROR;
            case ANALISIS_IA -> estadoSinIa(a);
            case REDACCION -> a.getEstado();
        });
        auditoria.registrar("TRABAJO_FALLIDO", ENTIDAD, t.getId(), t.getError());
    }

    /** Donde queda la audiencia mientras el análisis espera turno o si falló. */
    private static EstadoAudiencia estadoSinIa(Audiencia a) {
        if (a.getEstado() != EstadoAudiencia.ANALIZANDO) {
            return a.getEstado();
        }
        return a.getClasificadaEn() != null ? EstadoAudiencia.POR_REVISAR : EstadoAudiencia.POR_IDENTIFICAR;
    }

    private static void exigirIa(TrabajoTranscripcion t) {
        if (t.getTipo() == TipoTrabajo.TRANSCRIPCION) {
            throw new SolicitudInvalidaException("El trabajo " + t.getId() + " es de transcripción, no de IA.");
        }
    }

    private TrabajoReclamadoResponse respuesta(TrabajoTranscripcion t) {
        Grabacion g = t.getGrabacion();
        RangoHablantes r = RangoHablantes.de(t.getAudiencia());
        List<String> frases = t.getTipo() == TipoTrabajo.TRANSCRIPCION
                ? correccion.vocabulario(t.getAudiencia()).frasesRefuerzo() : null;
        return new TrabajoReclamadoResponse(t.getId(), t.getTipo(),
                g == null ? null : g.getUuid(),
                g == null ? null : g.getFormatoAudio().extension(),
                g == null ? null : g.getSha256Audio(),
                g == null ? null : g.getDuracionAudioSeg(),
                r.minimo(), r.maximo(), t.getPlazoHasta(), frases);
    }
}
