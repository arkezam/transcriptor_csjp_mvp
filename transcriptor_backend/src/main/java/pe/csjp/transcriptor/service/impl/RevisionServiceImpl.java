package pe.csjp.transcriptor.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.dto.request.DivisionRequest;
import pe.csjp.transcriptor.dto.request.IntervencionRequest;
import pe.csjp.transcriptor.dto.request.VozRequest;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.dto.response.TranscripcionResponse;
import pe.csjp.transcriptor.entity.AlertaRevisada;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.mapper.RevisionMapper;
import pe.csjp.transcriptor.mapper.TrabajoMapper;
import pe.csjp.transcriptor.repository.AlertaRevisadaRepository;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.GrabacionRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.repository.VozAudienciaRepository;
import pe.csjp.transcriptor.service.AnalisisIaService;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.ClasificacionService;
import pe.csjp.transcriptor.service.RevisionService;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;
import pe.csjp.transcriptor.service.reglas.ControlActa;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.UsuarioActual;

@Slf4j
@Service
@RequiredArgsConstructor
public class RevisionServiceImpl implements RevisionService {

    private static final Set<TipoActo> TURNOS = Set.of(TipoActo.ARGUMENTO, TipoActo.REPLICA, TipoActo.DUPLICA);
    private static final Pattern CLAVE_VALIDA = Pattern.compile("[A-Za-z0-9_-]{1,200}");

    private final AudienciaRepository audiencias;
    private final VozAudienciaRepository voces;
    private final IntervencionRepository intervenciones;
    private final GrabacionRepository grabaciones;
    private final TrabajoTranscripcionRepository trabajos;
    private final AlertaRevisadaRepository revisadas;
    private final ClasificacionService clasificacion;
    private final AnalisisIaService analisisIa;
    private final ControlActa control;
    private final RevisionMapper mapper;
    private final TrabajoMapper trabajoMapper;
    private final AuditoriaService auditoria;
    private final UsuarioActual usuario;
    private final AppProperties props;

    @Override
    @Transactional(readOnly = true)
    public TranscripcionResponse transcripcion(Long audienciaId) {
        return respuesta(buscar(audienciaId));
    }

    @Override
    @Transactional
    public TranscripcionResponse actualizarVoz(Long audienciaId, Long vozId, VozRequest r) {
        Audiencia a = buscar(audienciaId);
        exigirRevisable(a);
        VozAudiencia v = voces.findById(vozId)
                .filter(x -> x.getAudiencia().getId().equals(audienciaId))
                .orElseThrow(() -> new NoEncontradoException("No existe la voz " + vozId + " en la audiencia " + audienciaId));
        if (r.confirmada() && r.rol() == null) {
            throw new SolicitudInvalidaException("Indica quién es la voz antes de confirmarla.");
        }
        v.setRol(r.rol());
        v.setIndiceJuez(indiceJuez(a, r.rol(), r.indiceJuez()));
        v.setConfirmada(r.confirmada());
        voces.flush();
        auditoria.registrar(r.confirmada() ? "VOZ_CONFIRMADA" : "VOZ_ACTUALIZADA", "VozAudiencia", v.getId(),
                v.getEtiqueta() + " = " + r.rol() + (v.getIndiceJuez() == null ? "" : " " + v.getIndiceJuez()));

        if (clasificacion.vocesConfirmadas(audienciaId)) {
            if (a.getClasificadaEn() == null) {
                clasificacion.clasificarPorReglas(a);
                encolarAnalisisSiCorresponde(a);
            } else if (a.getEstado() == EstadoAudiencia.POR_IDENTIFICAR) {
                a.setEstado(EstadoAudiencia.POR_REVISAR);
            }
        } else if (a.getEstado() == EstadoAudiencia.POR_REVISAR) {
            a.setEstado(EstadoAudiencia.POR_IDENTIFICAR);
        }
        return respuesta(a);
    }

    @Override
    @Transactional
    public TranscripcionResponse clasificar(Long audienciaId) {
        Audiencia a = buscar(audienciaId);
        exigirRevisable(a);
        exigirLiteral(a, "volver a clasificar");
        if (!clasificacion.vocesConfirmadas(audienciaId)) {
            throw new ConflictoException("Confirma todas las voces antes de clasificar.");
        }
        clasificacion.clasificarPorReglas(a);
        return respuesta(a);
    }

    @Override
    @Transactional
    public IntervencionResponse actualizarIntervencion(Long intervencionId, IntervencionRequest r) {
        Intervencion i = buscarIntervencion(intervencionId);
        Audiencia a = i.getAudiencia();
        exigirRevisable(a);
        if (r.version() != null && !r.version().equals(i.getVersion())) {
            throw new ConflictoException("Otra persona modificó esta intervención. Recarga la revisión.");
        }
        TipoActo acto = r.acto();
        var seccion = r.seccion() != null ? r.seccion()
                : acto.getSeccionPorDefecto() != null ? acto.getSeccionPorDefecto() : i.getSeccion();
        // La petición de acreditación admite una parte o ninguna (null: ambas partes)
        var destino = acto.isRequiereDestino() || acto == TipoActo.PEDIR_ACREDITACION ? r.destino() : null;
        String subtipo = acto == TipoActo.INFORME_INCIDENTE ? subtipo(r.subtipoIncidencia()) : null;
        TipoActo turno = acto == TipoActo.CONCEDER_PALABRA || acto == TipoActo.TRASLADO ? turno(r.turno()) : null;

        boolean cambiaClasificacion = acto != i.getActo() || seccion != i.getSeccion() || destino != i.getDestino()
                || !Objects.equals(subtipo, i.getSubtipoIncidencia()) || turno != i.getTurno();
        if (cambiaClasificacion) {
            i.setClasificacionManual(true);
            if (i.getOrigenTexto() == OrigenTexto.FORMULA) {
                // Fórmula congelada al validar: con otro acto corresponde otra fórmula
                i.setTextoActa(null);
                i.setOrigenTexto(null);
            }
        }
        i.setActo(acto);
        i.setSeccion(seccion);
        i.setDestino(destino);
        i.setSubtipoIncidencia(subtipo);
        i.setTurno(turno);

        i.setRolCorregido(r.rolCorregido());
        i.setIndiceJuezCorregido(indiceJuez(a, r.rolCorregido(), r.indiceJuezCorregido()));

        String texto = r.textoActa() == null || r.textoActa().isBlank() ? null : r.textoActa().strip();
        if (!Objects.equals(texto, i.getTextoActa())) {
            i.setTextoActa(texto);
            i.setOrigenTexto(texto == null ? null : OrigenTexto.MANUAL);
            i.setCitas(null);
        }
        i.setConfirmada(r.confirmada());
        intervenciones.saveAndFlush(i);
        auditoria.registrar("INTERVENCION_EDITADA", "Intervencion", i.getId(),
                "#" + i.getOrden() + " " + acto + (cambiaClasificacion ? ", clasificación manual" : ""));
        return mapper.toResponse(a, i, intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()));
    }

    @Override
    @Transactional
    public List<IntervencionResponse> dividir(Long intervencionId, DivisionRequest r) {
        Intervencion i = buscarIntervencion(intervencionId);
        Audiencia a = i.getAudiencia();
        exigirRevisable(a);
        exigirLiteral(a, "dividir intervenciones");
        int k = r.indicePalabra();
        if (i.getPalabras() == null || k >= i.getPalabras().size()) {
            throw new SolicitudInvalidaException("La intervención no tiene una palabra " + k + " donde cortarla.");
        }
        List<Intervencion> lista = new ArrayList<>(intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()));
        Intervencion nueva = Intervenciones.dividir(i, k);
        lista.add(lista.indexOf(i) + 1, nueva);
        Intervenciones.renumerar(lista);
        intervenciones.save(nueva);
        intervenciones.flush();
        auditoria.registrar("INTERVENCION_DIVIDIDA", "Intervencion", i.getId(), "en la palabra " + k + ", nueva " + nueva.getId());
        return List.of(mapper.toResponse(a, i, lista), mapper.toResponse(a, nueva, lista));
    }

    @Override
    @Transactional
    public IntervencionResponse unirConAnterior(Long intervencionId) {
        Intervencion i = buscarIntervencion(intervencionId);
        Audiencia a = i.getAudiencia();
        exigirRevisable(a);
        exigirLiteral(a, "unir intervenciones");
        if (iaEnCurso(a)) {
            // La redacción pedida resume solo una de las partes: llegaría incompleta a la fila unida
            throw new ConflictoException("Hay un trabajo de IA en curso. Espera a que termine para unir intervenciones.");
        }
        List<Intervencion> lista = new ArrayList<>(intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()));
        int k = lista.indexOf(i);
        if (k <= 0) {
            throw new SolicitudInvalidaException("Es la primera intervención: no hay una anterior con la que unirla.");
        }
        Intervencion anterior = lista.get(k - 1);
        Intervenciones.unir(anterior, i);
        lista.remove(k);
        intervenciones.delete(i);
        Intervenciones.renumerar(lista);
        intervenciones.flush();
        auditoria.registrar("INTERVENCION_UNIDA", "Intervencion", anterior.getId(), "con la siguiente, " + intervencionId);
        return mapper.toResponse(a, anterior, lista);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertaResponse> alertas(Long audienciaId) {
        return calcularAlertas(buscar(audienciaId));
    }

    @Override
    @Transactional
    public void marcarRevisada(Long audienciaId, String clave) {
        Audiencia a = buscar(audienciaId);
        if (a.isValidada()) {
            throw new ConflictoException("El acta ya está validada.");
        }
        boolean revisable = calcularAlertas(a).stream()
                .anyMatch(x -> x.clave().equals(clave) && x.nivel() == AlertaResponse.Nivel.REVISAR);
        if (!revisable) {
            throw new SolicitudInvalidaException("No hay una alerta «" + clave + "» que se pueda marcar como revisada.");
        }
        if (revisadas.findByAudienciaIdAndClave(audienciaId, clave).isEmpty()) {
            AlertaRevisada x = new AlertaRevisada();
            x.setAudiencia(a);
            x.setClave(clave);
            x.setUsuario(usuario.nombre());
            revisadas.save(x);
            auditoria.registrar("ALERTA_REVISADA", "Audiencia", audienciaId, clave);
        }
    }

    @Override
    @Transactional
    public void desmarcarRevisada(Long audienciaId, String clave) {
        if (!CLAVE_VALIDA.matcher(clave).matches()) {
            throw new SolicitudInvalidaException("Clave de alerta no válida.");
        }
        revisadas.findByAudienciaIdAndClave(audienciaId, clave).ifPresent(x -> {
            revisadas.delete(x);
            auditoria.registrar("ALERTA_REABIERTA", "Audiencia", audienciaId, clave);
        });
    }

    // ---------- privados

    private void encolarAnalisisSiCorresponde(Audiencia a) {
        if (!props.ia().analisisAutomatico()) {
            return;
        }
        if (!iaEnCurso(a)) {
            analisisIa.encolarAnalisis(a.getId());
        }
    }

    private boolean iaEnCurso(Audiencia a) {
        return trabajos.existsByAudienciaIdAndTipoInAndEstadoIn(a.getId(),
                List.of(TipoTrabajo.ANALISIS_IA, TipoTrabajo.REDACCION), List.of(EstadoTrabajo.EN_COLA, EstadoTrabajo.EN_PROCESO));
    }

    private List<AlertaResponse> calcularAlertas(Audiencia a) {
        Grabacion g = grabaciones.findFirstByAudienciaIdOrderByIdDesc(a.getId()).orElse(null);
        Set<String> claves = revisadas.findByAudienciaId(a.getId()).stream()
                .map(AlertaRevisada::getClave).collect(Collectors.toSet());
        return control.alertas(a, g, voces.findByAudienciaIdOrderByEtiquetaAsc(a.getId()),
                intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()), claves);
    }

    private TranscripcionResponse respuesta(Audiencia a) {
        List<VozAudiencia> listaVoces = voces.findByAudienciaIdOrderByEtiquetaAsc(a.getId());
        List<Intervencion> lista = intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId());
        boolean confirmadas = !listaVoces.isEmpty() && listaVoces.stream().allMatch(VozAudiencia::isConfirmada);
        return new TranscripcionResponse(a.getId(), a.getEstado(), a.getDuracionTranscripcionSeg(), a.getPorVecinoPct(),
                a.getModeloAsr(), a.getClasificadaEn(), a.getModeloIa(), confirmadas, a.isLiteralEliminado(),
                listaVoces.stream().map(v -> mapper.toResponse(a, v)).toList(),
                lista.stream().map(i -> mapper.toResponse(a, i, lista)).toList(),
                trabajos.findFirstByAudienciaIdOrderByIdDesc(a.getId()).map(trabajoMapper::toResponse).orElse(null));
    }

    /** Juez: posición válida en el colegiado. Otro rol: sin posición. */
    private static Integer indiceJuez(Audiencia a, RolInterviniente rol, Integer indice) {
        if (rol != RolInterviniente.JUEZ) {
            return null;
        }
        int n = a.getColegiado().size();
        if (n == 0) {
            throw new SolicitudInvalidaException("Registra primero el colegiado de la audiencia.");
        }
        if (indice == null || indice < 0 || indice >= n) {
            throw new SolicitudInvalidaException("Indica cuál de los " + n + " integrantes del colegiado es (0 a " + (n - 1) + ").");
        }
        return indice;
    }

    private static String subtipo(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        if (!ClasificadorActos.SUBTIPOS_INCIDENCIA.contains(s)) {
            throw new SolicitudInvalidaException("Subtipo de incidencia no válido: " + s);
        }
        return s;
    }

    private static TipoActo turno(TipoActo t) {
        if (t != null && !TURNOS.contains(t)) {
            throw new SolicitudInvalidaException("El turno debe ser ARGUMENTO, REPLICA o DUPLICA.");
        }
        return t;
    }

    private static void exigirRevisable(Audiencia a) {
        if (a.isValidada()) {
            throw new ConflictoException("El acta de esta audiencia ya está validada. Reábrela para editarla.");
        }
        if (!a.isRevisable()) {
            throw new ConflictoException("La transcripción no está lista para revisar (estado: " + a.getEstado().getEtiqueta() + ").");
        }
    }

    /** Sin literal (se borró al validar) no hay palabras que clasificar ni dónde cortar. */
    private static void exigirLiteral(Audiencia a, String accion) {
        if (a.isLiteralEliminado()) {
            throw new ConflictoException("La transcripción literal se borró al validar el acta: ya no se puede " + accion
                    + ". Solo se puede corregir el texto del acta.");
        }
    }

    private Audiencia buscar(Long id) {
        return audiencias.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + id));
    }

    private Intervencion buscarIntervencion(Long id) {
        return intervenciones.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la intervención " + id));
    }
}
