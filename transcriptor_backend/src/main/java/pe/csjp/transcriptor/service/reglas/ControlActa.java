package pe.csjp.transcriptor.service.reglas;

import static pe.csjp.transcriptor.dto.response.AlertaResponse.Nivel.BLOQUEA;
import static pe.csjp.transcriptor.dto.response.AlertaResponse.Nivel.REVISAR;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Destino;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Nivel;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Vista;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRedaccion;
import pe.csjp.transcriptor.util.Etiquetas;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.util.Texto;

/** Alertas del acta (las del prototipo SIRA). Se calculan cada vez; no se guardan. */
@Component
@RequiredArgsConstructor
public class ControlActa {

    private static final double MAX_POR_VECINO_PCT = 5.0;
    private static final Pattern NO_ALFANUMERICO = Pattern.compile("[^a-z0-9 ]");

    private final RedactorFormulas formulas;
    private final VerificadorFuente verificador;
    private final AppProperties props;

    public List<AlertaResponse> alertas(Audiencia a, Grabacion g, List<VozAudiencia> voces,
                                        List<Intervencion> lista, Set<String> revisadas) {
        Alertas r = new Alertas(revisadas);
        if (a.isValidada()) {
            return List.of();
        }
        datosDelExpediente(a, r);
        if (lista.isEmpty()) {
            r.add("trans", BLOQUEA, "Falta la transcripción",
                    "Sube el video de la audiencia o espera a que termine la transcripción.", Destino.a(Vista.EXPEDIENTE));
            return r.ordenadas();
        }
        List<VozAudiencia> sinConfirmar = voces.stream().filter(v -> !v.isConfirmada()).toList();
        if (!sinConfirmar.isEmpty()) {
            int n = sinConfirmar.size();
            r.add("voces", BLOQUEA, n + (n == 1 ? " voz sin confirmar" : " voces sin confirmar"),
                    "Escucha un fragmento y confirma quién habla.",
                    new Destino(Vista.REVISION, null, sinConfirmar.getFirst().getId(), null));
        }
        if (g != null && g.getDuracionAudioSeg() != null && a.getDuracionTranscripcionSeg() != null
                && Math.abs(g.getDuracionAudioSeg() - a.getDuracionTranscripcionSeg()) > props.audio().toleranciaDuracionSeg()) {
            r.add("dur", BLOQUEA, "El audio y la transcripción no duran lo mismo",
                    "Audio " + Texto.tiempo(g.getDuracionAudioSeg()) + ", transcripción " + Texto.tiempo(a.getDuracionTranscripcionSeg())
                            + ". La conversión pudo quedar incompleta: vuelve a subir el video.", Destino.a(Vista.EXPEDIENTE));
        }
        if (a.getPorVecinoPct() != null && a.getPorVecinoPct() > MAX_POR_VECINO_PCT) {
            r.add("qa", REVISAR, "Palabras sin voz detectada cerca",
                    String.format("%.1f %% de las palabras. Puede haber texto que nadie dijo.", a.getPorVecinoPct()),
                    Destino.a(Vista.REVISION));
        }
        if (a.getClasificadaEn() == null) {
            return r.ordenadas();
        }

        String expediente = VerificadorFuente.datosExpediente(a);
        Asistencia asis = a.getAsistencia() == null ? new Asistencia() : a.getAsistencia();
        for (Intervencion i : lista) {
            intervencion(a, i, lista, asis, expediente, r);
        }

        Predicate<Predicate<Intervencion>> hay = p -> lista.stream().anyMatch(p);
        obligatorio(r, "acr", hay.test(i -> i.getActo() == TipoActo.PEDIR_ACREDITACION), "Acreditación de las partes");
        obligatorio(r, "inf", hay.test(i -> i.getActo() == TipoActo.INFORME_APELACION), "Informe del relator sobre la resolución apelada");
        obligatorio(r, "sus", hay.test(i -> i.getActo() == TipoActo.ARGUMENTO && i.getSeccion() == SeccionActa.APELACION),
                "Sustentación de la apelación");
        obligatorio(r, "not", hay.test(i -> i.getActo() == TipoActo.DISPOSICION), "Forma de notificación de la resolución");

        ausente(r, lista, LadoProcesal.DEMANDANTE, asis.getAbogadoDemandante(), asis.getDemandante());
        ausente(r, lista, LadoProcesal.DEMANDADO, asis.getAbogadoDemandado(), asis.getDemandado());
        abogadoDudoso(a, r, lista, LadoProcesal.DEMANDANTE, asis.getAbogadoDemandante());
        abogadoDudoso(a, r, lista, LadoProcesal.DEMANDADO, asis.getAbogadoDemandado());

        if (a.getHoraInicio() == null) {
            r.add("hi", BLOQUEA, "Falta la hora de inicio", "Dato manual del contorno.", new Destino(Vista.ACTA, null, null, "horaInicio"));
        }
        if (a.getHoraFin() == null) {
            r.add("hf", BLOQUEA, "Falta la hora de cierre", "Dato manual del contorno.", new Destino(Vista.ACTA, null, null, "horaFin"));
        }
        if (RedactorFormulas.requiereEstrado(a, lista) && (a.getFechaEstrado() == null || a.getHoraEstrado() == null)) {
            r.add("estrado", BLOQUEA, "Falta el día y la hora de la notificación por estrado",
                    "Una parte no autorizó su casilla electrónica: la sentencia se le notifica por estrado.",
                    new Destino(Vista.ACTA, null, null, "fechaEstrado"));
        }
        return r.ordenadas();
    }

    /** Varios abogados registrados para la parte, ninguno marcado y no se nombró a ninguno al acreditarse. */
    private static void abogadoDudoso(Audiencia a, Alertas r, List<Intervencion> lista, LadoProcesal lado, Boolean asistio) {
        if (Boolean.TRUE.equals(asistio) && AbogadosPresentes.de(a, lado, lista).dudoso()) {
            r.add("abog-" + lado.name().toLowerCase(), REVISAR, "¿Qué abogado de la " + Etiquetas.parte(lado) + " asistió?",
                    "La intranet registra a varios. En el acta va el primero; márcalo en el expediente si fue otro.",
                    Destino.a(Vista.EXPEDIENTE));
        }
    }

    private static void datosDelExpediente(Audiencia a, Alertas r) {
        Expediente e = a.getExpediente();
        List<String> falta = new ArrayList<>();
        if (vacio(e.getNumero())) falta.add("número");
        if (vacio(e.getMateria())) falta.add("materia");
        if (vacio(e.getProceso())) falta.add("proceso");
        if (vacio(e.getProcedencia())) falta.add("procedencia");
        if (a.getColegiado().isEmpty()) falta.add("colegiado");
        if (vacio(a.getRelator())) falta.add("relator");
        if (vacio(a.getSecretario())) falta.add("secretario(a)");
        if (e.getPartes().stream().noneMatch(p -> p.getLado() == LadoProcesal.DEMANDANTE)) falta.add("demandante");
        if (e.getPartes().stream().noneMatch(p -> p.getLado() == LadoProcesal.DEMANDADO)) falta.add("demandado");
        if (!falta.isEmpty()) {
            r.add("campos", BLOQUEA, "Faltan datos del expediente", String.join(", ", falta), Destino.a(Vista.EXPEDIENTE));
        }
        if (a.getApelante() == null) {
            r.add("apelante", BLOQUEA, "Falta indicar quién apela",
                    "De ese dato dependen los roles de apelante y recurrido.", Destino.a(Vista.EXPEDIENTE));
        }
        if (a.getTipoResolucion() == null) {
            r.add("tipo", BLOQUEA, "Falta indicar si se apela una sentencia o un auto",
                    "De ese dato depende la forma de notificación.", Destino.a(Vista.EXPEDIENTE));
        }
        if (a.getColegiado().size() > 1 && a.indiceDirector() == null) {
            r.add("director", REVISAR, "No se marcó al director de debates",
                    "Se asume que es " + a.getColegiado().get(RolEfectivo.director(a)).getNombre() + ".", Destino.a(Vista.EXPEDIENTE));
        }
    }

    private void intervencion(Audiencia a, Intervencion i, List<Intervencion> lista, Asistencia asis,
                              String expediente, Alertas r) {
        TipoActo acto = i.getActo();
        RolEfectivo rol = RolEfectivo.de(i);
        String quien = rol != null ? Etiquetas.hablante(a, rol, true, formulas.cargos()) : i.getVoz() != null ? i.getVoz().getEtiqueta() : "Sin voz";
        String donde = Texto.tiempo(i.getInicioSeg()) + " · " + quien;
        Destino ir = new Destino(Vista.REVISION, i.getId(), null, null);
        String id = String.valueOf(i.getId());

        if (acto == TipoActo.SIN_CLASIFICAR) {
            r.add("cl" + id, BLOQUEA, "Intervención sin clasificar", donde, ir);
        }
        if (acto == TipoActo.NO_TRANSCRIBIBLE) {
            r.add("nt" + id, REVISAR, "Tramo no transcribible", donde + ". Queda fuera del acta.", ir);
        }
        if (!acto.entraEnActa()) {
            return;
        }
        String texto = formulas.textoFinal(a, i, lista);
        boolean oficial = acto.getTipoRedaccion() == TipoRedaccion.OFICIAL;
        String literal = Intervenciones.literal(i);
        if (texto.isBlank()) {
            r.add("rd" + id, BLOQUEA, oficial ? "Falta el texto oficial de la resolución" : "Falta la redacción", donde, ir);
        } else if (i.getTextoActa() != null && !oficial && !literal.isBlank()) {
            List<String> dudas = verificador.verificar(texto, literal, expediente);
            if (!dudas.isEmpty()) {
                String huella = Integer.toHexString(Texto.norm(String.join(",", dudas)).hashCode());
                r.add("vf" + id + "-" + huella, REVISAR, "Dato que no está en la fuente",
                        donde + ": " + String.join(", ", dudas.subList(0, Math.min(5, dudas.size()))), ir);
            }
        }
        String citaFalsa = citaQueNoSeDijo(i, literal);
        if (citaFalsa != null) {
            r.add("ct" + id, REVISAR, "La IA citó algo que no se dijo",
                    Texto.tiempo(i.getInicioSeg()) + " · «" + recortar(citaFalsa, 90) + "»", ir);
        }
        if (acto.isRequiereConfirmacion() && !i.isConfirmada()) {
            r.add("cf" + id, BLOQUEA, "Confirmar texto con efecto procesal",
                    Texto.tiempo(i.getInicioSeg()) + " · " + acto.getEtiqueta(), ir);
        }
        if (acto.isRequiereDestino() && i.getDestino() == null && i.getTextoActa() == null) {
            r.add("ds" + id, BLOQUEA, "Falta indicar a qué parte se refiere",
                    Texto.tiempo(i.getInicioSeg()) + " · " + acto.getEtiqueta(), ir);
        }
        if (rol != null && Boolean.FALSE.equals(asiste(asis, rol.rol()))) {
            r.add("au" + rol.rol().name(), BLOQUEA, "Interviene alguien marcado como ausente",
                    Etiquetas.hablante(a, rol, true, formulas.cargos()), Destino.a(Vista.EXPEDIENTE));
        }
    }

    /** La primera cita del LLM que no aparece en el literal (sin tildes ni puntuación), o null. */
    private static String citaQueNoSeDijo(Intervencion i, String literal) {
        if (i.getCitas() == null || i.getCitas().isEmpty() || literal.isBlank()) {
            return null;
        }
        String fuente = plano(literal);
        return i.getCitas().stream()
                .filter(c -> !plano(c).isEmpty() && !fuente.contains(plano(c)))
                .findFirst().orElse(null);
    }

    private static void obligatorio(Alertas r, String id, boolean ok, String texto) {
        if (!ok) {
            r.add("ob_" + id, REVISAR, "No se encontró un acto obligatorio", texto, Destino.a(Vista.REVISION));
        }
    }

    private static void ausente(Alertas r, List<Intervencion> lista, LadoProcesal lado, Boolean abogado, Boolean parte) {
        boolean nadie = !Boolean.TRUE.equals(abogado) && !Boolean.TRUE.equals(parte);
        boolean informe = lista.stream().anyMatch(i -> i.getActo() == TipoActo.INFORME_NOTIFICACION
                && (i.getDestino() == lado || i.getDestino() == null));
        if (nadie && !informe) {
            r.add("ausn" + lado.name(), REVISAR, "Falta la constancia de notificación",
                    "La " + Etiquetas.parte(lado) + " está ausente y no hay informe del relator.", Destino.a(Vista.EXPEDIENTE));
        }
    }

    private static Boolean asiste(Asistencia as, RolInterviniente rol) {
        return switch (rol) {
            case ABOGADO_DEMANDANTE -> as.getAbogadoDemandante();
            case DEMANDANTE -> as.getDemandante();
            case ABOGADO_DEMANDADO -> as.getAbogadoDemandado();
            case DEMANDADO -> as.getDemandado();
            default -> null;
        };
    }

    private static String plano(String s) {
        return NO_ALFANUMERICO.matcher(Texto.norm(s)).replaceAll("").replaceAll("\\s+", " ").trim();
    }

    private static String recortar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    /** Sin repetir claves; primero las abiertas y, dentro de ellas, las que bloquean. */
    private static final class Alertas {
        private final Set<String> revisadas;
        private final Map<String, AlertaResponse> porClave = new LinkedHashMap<>();

        Alertas(Set<String> revisadas) {
            this.revisadas = revisadas;
        }

        void add(String clave, Nivel nivel, String titulo, String detalle, Destino destino) {
            porClave.putIfAbsent(clave, new AlertaResponse(clave, nivel, titulo, detalle, destino,
                    nivel == REVISAR && revisadas.contains(clave)));
        }

        List<AlertaResponse> ordenadas() {
            return porClave.values().stream()
                    .sorted(Comparator.comparing(AlertaResponse::revisada).thenComparing(AlertaResponse::nivel))
                    .toList();
        }
    }
}
