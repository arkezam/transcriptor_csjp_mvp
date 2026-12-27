package pe.csjp.transcriptor.service.impl;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.dto.request.RedaccionIaRequest;
import pe.csjp.transcriptor.dto.response.ActoResponse;
import pe.csjp.transcriptor.dto.response.OpcionResponse;
import pe.csjp.transcriptor.dto.response.TrabajoResponse;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse;
import pe.csjp.transcriptor.dto.worker.ContextoIaResponse.IntervencionIa;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest.Clasificacion;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest.Redaccion;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.mapper.TrabajoMapper;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AnalisisIaService;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.ClasificacionService;
import pe.csjp.transcriptor.service.CorreccionService;
import pe.csjp.transcriptor.service.reglas.CorrectorTranscripcion;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;
import pe.csjp.transcriptor.service.reglas.RedactorFormulas;
import pe.csjp.transcriptor.util.Etiquetas;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.RolEfectivo;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalisisIaServiceImpl implements AnalisisIaService {

    private static final List<TipoTrabajo> TIPOS_IA = List.of(TipoTrabajo.ANALISIS_IA, TipoTrabajo.REDACCION);
    private static final List<EstadoTrabajo> ACTIVOS = List.of(EstadoTrabajo.EN_COLA, EstadoTrabajo.EN_PROCESO);
    private static final Set<TipoActo> TURNOS = Set.of(TipoActo.ARGUMENTO, TipoActo.REPLICA, TipoActo.DUPLICA);
    private static final int MAX_CITA = 500;

    private final AudienciaRepository audiencias;
    private final IntervencionRepository intervenciones;
    private final TrabajoTranscripcionRepository trabajos;
    private final ClasificacionService clasificacion;
    private final TrabajoMapper trabajoMapper;
    private final AuditoriaService auditoria;
    private final CorreccionService correccion;

    @Override
    @Transactional
    public TrabajoResponse encolarAnalisis(Long audienciaId) {
        Audiencia a = exigirListaParaIa(audienciaId);
        // El análisis parte de la clasificación por reglas, para que haya una base aunque el LLM falle
        if (a.getClasificadaEn() == null) {
            clasificacion.clasificarPorReglas(a);
        }
        return encolar(a, TipoTrabajo.ANALISIS_IA, null);
    }

    @Override
    @Transactional
    public TrabajoResponse encolarRedaccion(Long audienciaId, RedaccionIaRequest r) {
        Audiencia a = exigirListaParaIa(audienciaId);
        if (a.getClasificadaEn() == null) {
            throw new ConflictoException("Primero clasifica las intervenciones.");
        }
        List<Intervencion> lista = intervenciones.findByAudienciaIdOrderByOrdenAsc(audienciaId);
        List<Long> pedidas = r == null || r.intervencionesIds() == null ? List.of() : r.intervencionesIds();
        List<Long> ids;
        if (pedidas.isEmpty()) {
            ids = lista.stream()
                    .filter(i -> RedactorFormulas.redactablePorIa(i) && i.getTextoActa() == null)
                    .map(Intervencion::getId)
                    .toList();
        } else {
            Map<Long, Intervencion> porId = lista.stream().collect(Collectors.toMap(Intervencion::getId, Function.identity()));
            for (Long id : pedidas) {
                Intervencion i = porId.get(id);
                if (i == null) {
                    throw new SolicitudInvalidaException("La intervención " + id + " no es de esta audiencia.");
                }
                if (i.getOrigenTexto() == OrigenTexto.MANUAL) {
                    throw new SolicitudInvalidaException("La intervención #" + i.getOrden() + " tiene texto escrito a mano: bórralo para que la redacte la IA.");
                }
                if (!RedactorFormulas.redactablePorIa(i)) {
                    throw new SolicitudInvalidaException("La intervención #" + i.getOrden() + " es «" + i.getActo().getEtiqueta()
                            + "»: la IA solo redacta resúmenes e informes.");
                }
            }
            ids = List.copyOf(new java.util.LinkedHashSet<>(pedidas));
        }
        if (ids.isEmpty()) {
            throw new SolicitudInvalidaException("No hay resúmenes ni informes pendientes de redactar.");
        }
        return encolar(a, TipoTrabajo.REDACCION, ids);
    }

    @Override
    @Transactional(readOnly = true)
    public ContextoIaResponse contexto(TrabajoTranscripcion t) {
        Audiencia a = t.getAudiencia();
        Set<Long> pedidas = t.getTipo() == TipoTrabajo.REDACCION && t.getIntervencionesIds() != null
                ? new HashSet<>(t.getIntervencionesIds()) : Set.of();
        List<IntervencionIa> lista = intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()).stream()
                .map(i -> {
                    RolEfectivo rol = RolEfectivo.de(i);
                    boolean redactar = t.getTipo() == TipoTrabajo.REDACCION ? pedidas.contains(i.getId()) : RedactorFormulas.redactablePorIa(i);
                    return new IntervencionIa(i.getId(), i.getOrden(), i.getInicioSeg(), i.getFinSeg(),
                            Etiquetas.hablante(a, rol, false), rol == null ? null : rol.lado(),
                            Intervenciones.literal(i), i.getActo(), i.getSeccion(), i.getDestino(),
                            i.isClasificacionManual(), i.getOrigenTexto() == OrigenTexto.MANUAL, redactar);
                })
                .toList();
        return new ContextoIaResponse(t.getId(), t.getTipo(), a.getTipoResolucion(), a.getApelante(),
                Arrays.stream(TipoActo.values()).map(ActoResponse::de).toList(),
                Arrays.stream(SeccionActa.values()).map(OpcionResponse::de).toList(),
                ClasificadorActos.SUBTIPOS_INCIDENCIA, lista);
    }

    @Override
    @Transactional
    public void aplicar(TrabajoTranscripcion t, ResultadoAnalisisRequest r) {
        Audiencia a = t.getAudiencia();
        Map<Long, Intervencion> porId = intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()).stream()
                .collect(Collectors.toMap(Intervencion::getId, Function.identity()));
        int clasificadas = 0, redactadas = 0, ignoradas = 0;

        if (t.getTipo() == TipoTrabajo.ANALISIS_IA && r.clasificaciones() != null) {
            for (Clasificacion c : r.clasificaciones()) {
                Intervencion i = porId.get(c.intervencionId());
                if (i == null) {
                    ignoradas++;
                } else if (!i.isClasificacionManual()) {
                    clasificar(i, c);
                    clasificadas++;
                }
            }
        }
        Set<Long> pedidas = t.getTipo() == TipoTrabajo.REDACCION && t.getIntervencionesIds() != null
                ? new HashSet<>(t.getIntervencionesIds()) : null;
        if (r.redacciones() != null) {
            // Si la IA repite un error de la transcripción («de Mandada»), se corrige igual que el literal
            var vocabulario = correccion.vocabulario(a);
            for (Redaccion d : r.redacciones()) {
                Intervencion i = porId.get(d.intervencionId());
                if (i == null) {
                    ignoradas++;
                    continue;
                }
                // Nunca sobre texto de Relatoría, fórmulas ni resoluciones
                if ((pedidas != null && !pedidas.contains(i.getId())) || !RedactorFormulas.redactablePorIa(i)) {
                    continue;
                }
                i.setTextoActa(CorrectorTranscripcion.corregirTexto(d.texto().strip(), vocabulario));
                i.setOrigenTexto(OrigenTexto.IA);
                i.setCitas(d.citas() == null ? null : d.citas().stream()
                        .filter(x -> x != null && !x.isBlank())
                        .map(x -> x.strip().length() > MAX_CITA ? x.strip().substring(0, MAX_CITA) : x.strip())
                        .map(x -> CorrectorTranscripcion.corregirTexto(x, vocabulario))
                        .limit(4)
                        .toList());
                redactadas++;
            }
        }
        if (ignoradas > 0) {
            log.warn("Trabajo {}: {} resultados de intervenciones que ya no existen (se dividieron o se reemplazó la transcripción)",
                    t.getId(), ignoradas);
        }
        a.setModeloIa(r.modelo());
        a.setVersionPrompt(r.versionPrompt());
        if (t.getTipo() == TipoTrabajo.ANALISIS_IA) {
            a.setClasificadaEn(Instant.now());
            if (a.getEstado() == EstadoAudiencia.ANALIZANDO) {
                a.setEstado(clasificacion.vocesConfirmadas(a.getId()) ? EstadoAudiencia.POR_REVISAR : EstadoAudiencia.POR_IDENTIFICAR);
            }
        }
        auditoria.registrar(t.getTipo() == TipoTrabajo.ANALISIS_IA ? "ANALISIS_IA_RECIBIDO" : "REDACCION_IA_RECIBIDA",
                "Audiencia", a.getId(), clasificadas + " clasificadas, " + redactadas + " redactadas · " + r.modelo());
    }

    // ---------- privados

    private void clasificar(Intervencion i, Clasificacion c) {
        TipoActo acto = c.acto();
        i.setActo(acto);
        i.setSeccion(c.seccion() != null ? c.seccion()
                : acto.getSeccionPorDefecto() != null ? acto.getSeccionPorDefecto() : i.getSeccion());
        i.setDestino(acto.isRequiereDestino() || acto == TipoActo.PEDIR_ACREDITACION ? (c.destino() != null ? c.destino() : i.getDestino()) : null);
        // Set.of y List.of lanzan NullPointerException con contains(null): el LLM manda null cuando no aplica
        if (acto == TipoActo.CONCEDER_PALABRA || acto == TipoActo.TRASLADO) {
            boolean turnoValido = c.turno() != null && TURNOS.contains(c.turno());
            i.setTurno(turnoValido ? c.turno() : i.getTurno() != null ? i.getTurno() : TipoActo.ARGUMENTO);
        } else {
            i.setTurno(null);
        }
        if (acto == TipoActo.INFORME_INCIDENTE) {
            List<String> subtipos = ClasificadorActos.SUBTIPOS_INCIDENCIA;
            boolean subtipoValido = c.subtipoIncidencia() != null && subtipos.contains(c.subtipoIncidencia());
            i.setSubtipoIncidencia(subtipoValido ? c.subtipoIncidencia()
                    : i.getSubtipoIncidencia() != null ? i.getSubtipoIncidencia() : subtipos.getLast());
        } else {
            i.setSubtipoIncidencia(null);
        }
        RedactorFormulas.descartarTextoIaQueNoCorresponde(i);
    }

    private Audiencia exigirListaParaIa(Long audienciaId) {
        Audiencia a = audiencias.findById(audienciaId)
                .orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + audienciaId));
        if (a.isValidada()) {
            throw new ConflictoException("El acta de esta audiencia ya está validada.");
        }
        if (!a.isRevisable()) {
            throw new ConflictoException("La transcripción no está lista (estado: " + a.getEstado().getEtiqueta() + ").");
        }
        if (a.isLiteralEliminado()) {
            throw new ConflictoException("La transcripción literal se borró al validar el acta: la IA ya no tiene qué leer.");
        }
        if (!clasificacion.vocesConfirmadas(audienciaId)) {
            throw new ConflictoException("Confirma todas las voces antes de pedir la IA: sin roles no se puede clasificar.");
        }
        if (trabajos.existsByAudienciaIdAndTipoInAndEstadoIn(audienciaId, TIPOS_IA, ACTIVOS)) {
            throw new ConflictoException("Ya hay un trabajo de IA en curso para esta audiencia.");
        }
        return a;
    }

    private TrabajoResponse encolar(Audiencia a, TipoTrabajo tipo, List<Long> ids) {
        TrabajoTranscripcion t = new TrabajoTranscripcion();
        t.setAudiencia(a);
        t.setTipo(tipo);
        t.setEstado(EstadoTrabajo.EN_COLA);
        t.setIntervencionesIds(ids);
        trabajos.save(t);
        auditoria.registrar("TRABAJO_ENCOLADO", "TrabajoTranscripcion", t.getId(),
                tipo + (ids == null ? "" : ", " + ids.size() + " intervenciones"));
        return trabajoMapper.toResponse(t);
    }
}
