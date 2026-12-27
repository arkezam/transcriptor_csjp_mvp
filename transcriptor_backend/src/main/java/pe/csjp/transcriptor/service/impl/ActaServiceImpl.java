package pe.csjp.transcriptor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.dto.acta.ActaDocumento;
import pe.csjp.transcriptor.dto.acta.ActaResponse;
import pe.csjp.transcriptor.dto.acta.ActaVersionResponse;
import pe.csjp.transcriptor.dto.acta.ArchivoDescarga;
import pe.csjp.transcriptor.dto.acta.FormatoActa;
import pe.csjp.transcriptor.dto.request.ReaperturaRequest;
import pe.csjp.transcriptor.dto.request.ValidacionRequest;
import pe.csjp.transcriptor.dto.request.VersionRequest;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.entity.ActaVersion;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.EstadoActa;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.integration.ConversorPdf;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.integration.word.GeneradorWord;
import pe.csjp.transcriptor.repository.ActaVersionRepository;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.ActaService;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.PlantillaService;
import pe.csjp.transcriptor.service.RevisionService;
import pe.csjp.transcriptor.service.reglas.AbogadosPresentes;
import pe.csjp.transcriptor.service.reglas.ArmadorActa;
import pe.csjp.transcriptor.service.reglas.RedactorFormulas;
import pe.csjp.transcriptor.util.HashUtil;
import pe.csjp.transcriptor.util.UsuarioActual;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActaServiceImpl implements ActaService {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<TipoTrabajo> TIPOS_IA = List.of(TipoTrabajo.ANALISIS_IA, TipoTrabajo.REDACCION);
    private static final List<EstadoTrabajo> ACTIVOS = List.of(EstadoTrabajo.EN_COLA, EstadoTrabajo.EN_PROCESO);

    private final AudienciaRepository audiencias;
    private final IntervencionRepository intervenciones;
    private final ActaVersionRepository versiones;
    private final TrabajoTranscripcionRepository trabajos;
    private final RevisionService revision;
    private final PlantillaService plantillas;
    private final ArmadorActa armador;
    private final RedactorFormulas formulas;
    private final GeneradorWord generador;
    private final ConversorPdf pdf;
    private final AlmacenArchivos almacen;
    private final DirectoriosTrabajo dirs;
    private final AuditoriaService auditoria;
    private final UsuarioActual usuario;
    private final AppProperties props;

    @Override
    @Transactional(readOnly = true)
    public ActaResponse obtener(Long audienciaId) {
        Audiencia a = buscar(audienciaId);
        return respuesta(a, documentoVigente(a));
    }

    @Override
    @Transactional
    public ActaVersionResponse guardarVersion(Long audienciaId, VersionRequest r) {
        Audiencia a = buscar(audienciaId);
        if (a.isValidada()) {
            throw new ConflictoException("El acta ya está validada: su versión quedó guardada al validarla.");
        }
        ActaVersion v = nuevaVersion(a, armar(a, true), EstadoActa.BORRADOR, r == null ? null : r.comentario());
        auditoria.registrar("ACTA_VERSION_GUARDADA", "Audiencia", audienciaId, "versión " + v.getNumero());
        return toResponse(v);
    }

    @Override
    @Transactional
    public ActaResponse validar(Long audienciaId, ValidacionRequest r) {
        Audiencia a = buscar(audienciaId);
        exigirValidable(a);

        List<Intervencion> lista = intervenciones.findByAudienciaIdOrderByOrdenAsc(audienciaId);
        congelarFormulas(a, lista);
        ActaDocumento doc = armador.armar(a, lista, false);
        ActaVersion v = nuevaVersion(a, doc, EstadoActa.VALIDADA,
                r.comentario() == null || r.comentario().isBlank() ? "Validada" : r.comentario().strip());

        byte[] docx = generador.generar(doc, plantillas.contenido(a.getSala().getId()));
        v.setRutaDocumento(guardarDocumento(a, v.getNumero(), docx));
        v.setSha256Documento(HashUtil.sha256(docx));

        a.setEstado(EstadoAudiencia.VALIDADA);
        a.setValidadaPor(usuario.nombre());
        a.setValidadaEn(Instant.now());
        auditoria.registrar("ACTA_VALIDADA", "Audiencia", audienciaId,
                "versión " + v.getNumero() + " · contrastada con la grabación · sha256 " + v.getSha256Documento());

        recordarAbogadosPresentes(a, lista);
        if (props.acta().borrarLiteral()) {
            int fuera = eliminarLiteral(a, lista);
            auditoria.registrar("LITERAL_ELIMINADO", "Audiencia", audienciaId,
                    "Transcripción literal y palabras borradas; " + fuera + " intervenciones fuera del acta eliminadas");
        }
        log.info("Acta de la audiencia {} validada: versión {}", audienciaId, v.getNumero());
        return respuesta(a, doc);
    }

    /**
     * Quién asistió se deduce de la acreditación, que está en el literal. Al validar se guarda como
     * marca: si se reabre el acta sin el literal, el bloque de cada parte sigue igual.
     */
    private static void recordarAbogadosPresentes(Audiencia a, List<Intervencion> lista) {
        Asistencia as = a.getAsistencia() == null ? new Asistencia() : a.getAsistencia();
        for (LadoProcesal l : LadoProcesal.values()) {
            boolean asiste = Boolean.TRUE.equals(l == LadoProcesal.DEMANDANTE ? as.getAbogadoDemandante() : as.getAbogadoDemandado());
            boolean sinMarcas = a.getAbogados().stream().noneMatch(x -> x.getLado() == l && x.getAsistio() != null);
            if (asiste && sinMarcas) {
                AbogadosPresentes.de(a, l, lista).abogados().forEach(x -> x.setAsistio(true));
            }
        }
    }

    @Override
    @Transactional
    public ActaResponse reabrir(Long audienciaId, ReaperturaRequest r) {
        Audiencia a = buscar(audienciaId);
        if (!a.isValidada()) {
            throw new ConflictoException("El acta no está validada.");
        }
        a.setEstado(EstadoAudiencia.POR_REVISAR);
        a.setValidadaPor(null);
        a.setValidadaEn(null);
        auditoria.registrar("ACTA_REABIERTA", "Audiencia", audienciaId, r.motivo().strip());
        return respuesta(a, armar(a, true));
    }

    @Override
    @Transactional
    public ArchivoDescarga documento(Long audienciaId, Integer numeroVersion, FormatoActa formato) {
        Audiencia a = buscar(audienciaId);
        ActaVersion v = numeroVersion != null
                ? versiones.findByAudienciaIdAndNumero(audienciaId, numeroVersion)
                .orElseThrow(() -> new NoEncontradoException("No existe la versión " + numeroVersion + " del acta."))
                : a.isValidada() ? validadaVigente(a) : null;

        byte[] docx;
        String detalle;
        if (v == null) {
            docx = generador.generar(armar(a, true), plantillas.contenido(a.getSala().getId()));
            detalle = "borrador";
        } else if (v.getRutaDocumento() != null) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            almacen.leer(v.getRutaDocumento(), out);
            docx = out.toByteArray();
            detalle = "v" + v.getNumero();
        } else {
            docx = generador.generar(leer(v), plantillas.contenido(a.getSala().getId()));
            detalle = "v" + v.getNumero() + " borrador";
        }
        byte[] contenido = formato == FormatoActa.PDF ? pdf.convertir(docx) : docx;
        auditoria.registrar("ACTA_DESCARGADA", "Audiencia", audienciaId, formato.extension() + " · " + detalle);
        String nombre = "Acta " + a.getExpediente().getNumero().replaceAll("[^\\w.-]", "-") + " " + detalle + "." + formato.extension();
        return new ArchivoDescarga(nombre, formato.tipo(), contenido);
    }

    // ---------- validación

    private void exigirValidable(Audiencia a) {
        if (a.isValidada()) {
            throw new ConflictoException("El acta ya está validada.");
        }
        if (a.getEstado() != EstadoAudiencia.POR_REVISAR) {
            throw new ConflictoException(switch (a.getEstado()) {
                case ANALIZANDO -> "Espera a que termine el análisis con IA.";
                case POR_IDENTIFICAR -> "Confirma primero todas las voces.";
                default -> "La transcripción no está lista para validar (estado: " + a.getEstado().getEtiqueta() + ").";
            });
        }
        if (trabajos.existsByAudienciaIdAndTipoInAndEstadoIn(a.getId(), TIPOS_IA, ACTIVOS)) {
            throw new ConflictoException("Hay un trabajo de IA en curso: espera a que termine antes de validar.");
        }
        List<AlertaResponse> abiertas = revision.alertas(a.getId()).stream()
                .filter(x -> !(x.nivel() == AlertaResponse.Nivel.REVISAR && x.revisada())).toList();
        if (!abiertas.isEmpty()) {
            String ejemplos = abiertas.stream().limit(3).map(AlertaResponse::titulo).collect(Collectors.joining("; "));
            int n = abiertas.size();
            throw new ConflictoException((n == 1 ? "Falta 1 control" : "Faltan " + n + " controles")
                    + " por resolver antes de validar: " + ejemplos + (n > 3 ? "…" : "."));
        }
    }

    /**
     * Las fórmulas se calculan con el literal y las demás intervenciones. Al validar se guardan como
     * texto: si después se borra el literal o cambia una regla, el acta no cambia.
     */
    private void congelarFormulas(Audiencia a, List<Intervencion> lista) {
        Map<Intervencion, String> textos = new LinkedHashMap<>();
        for (Intervencion i : lista) {
            if (i.getActo().entraEnActa() && i.getTextoActa() == null) {
                String t = formulas.textoFinal(a, i, lista);
                if (!t.isEmpty()) {
                    textos.put(i, t);
                }
            }
        }
        textos.forEach((i, t) -> {
            i.setTextoActa(t);
            i.setOrigenTexto(OrigenTexto.FORMULA);
        });
    }

    /** RA 000022-2025-CE-PJ: no se conserva la transcripción íntegra. Devuelve cuántas se borraron. */
    private int eliminarLiteral(Audiencia a, List<Intervencion> lista) {
        List<Intervencion> fuera = lista.stream().filter(i -> !i.getActo().entraEnActa()).toList();
        intervenciones.deleteAll(fuera);
        lista.stream().filter(i -> i.getActo().entraEnActa()).forEach(i -> {
            i.setTextoLiteral(null);
            i.setPalabras(null);
            i.setCitas(null);
        });
        a.setLiteralEliminadoEn(Instant.now());
        return fuera.size();
    }

    private String guardarDocumento(Audiencia a, int numero, byte[] docx) {
        Path tmp = null;
        try {
            tmp = Files.createTempFile(dirs.temporal(), "acta-", ".docx");
            Files.write(tmp, docx);
            int anio = a.getFechaHora().getYear();
            return almacen.guardar(tmp, "actas/" + anio + "/audiencia-" + a.getId() + "/acta-v" + numero + ".docx");
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo guardar el Word del acta validada.", e, true);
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

    // ---------- auxiliares

    private ActaDocumento documentoVigente(Audiencia a) {
        if (a.isValidada()) {
            ActaVersion v = validadaVigente(a);
            if (v != null) {
                return leer(v);
            }
        }
        return armar(a, true);
    }

    private ActaVersion validadaVigente(Audiencia a) {
        return versiones.findTopByAudienciaIdAndEstadoOrderByNumeroDesc(a.getId(), EstadoActa.VALIDADA).orElse(null);
    }

    private ActaDocumento armar(Audiencia a, boolean borrador) {
        return armador.armar(a, intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()), borrador);
    }

    private ActaVersion nuevaVersion(Audiencia a, ActaDocumento doc, EstadoActa estado, String comentario) {
        int n = versiones.findTopByAudienciaIdOrderByNumeroDesc(a.getId()).map(ActaVersion::getNumero).orElse(0) + 1;
        ActaVersion v = new ActaVersion();
        v.setAudiencia(a);
        v.setNumero(n);
        v.setEstado(estado);
        v.setAutor(usuario.nombre());
        v.setComentario(comentario == null || comentario.isBlank() ? null : comentario.strip());
        v.setContenido(JSON.writeValueAsString(doc));
        return versiones.save(v);
    }

    private static ActaDocumento leer(ActaVersion v) {
        return JSON.readValue(v.getContenido(), ActaDocumento.class);
    }

    private ActaResponse respuesta(Audiencia a, ActaDocumento doc) {
        return new ActaResponse(a.getId(), a.getEstado(), a.isValidada(), a.getValidadaPor(), a.getValidadaEn(),
                a.getLiteralEliminadoEn(), props.acta().borrarLiteral(), doc,
                versiones.findByAudienciaIdOrderByNumeroDesc(a.getId()).stream().map(ActaServiceImpl::toResponse).toList());
    }

    private static ActaVersionResponse toResponse(ActaVersion v) {
        return new ActaVersionResponse(v.getId(), v.getNumero(), v.getEstado(), v.getAutor(), v.getCreadoEn(),
                v.getComentario(), v.getSha256Documento());
    }

    private Audiencia buscar(Long id) {
        return audiencias.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + id));
    }
}
