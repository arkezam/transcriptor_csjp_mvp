package pe.csjp.transcriptor.service.reglas;

import static pe.csjp.transcriptor.util.Texto.contar;
import static pe.csjp.transcriptor.util.Texto.tiene;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.util.Texto;

/**
 * Propone quién es cada voz por lo que dice (regla del prototipo SIRA). No usa huellas de voz.
 * La propuesta queda sin confirmar: Relatoría escucha un fragmento y confirma.
 */
@Component
public class SugeridorRoles {

    private static final Pattern LLAMA_RELATOR = Pattern.compile("(senor|senora|doctor)a? relator");
    private static final Pattern CONDUCE = Pattern.compile("uso de la palabra|corre(mos)? traslado|procedan a acreditarse");
    private static final Pattern DA_CUENTA = Pattern.compile("se esta grabando|doy cuenta|es materia de apelacion");
    private static final Pattern SE_DIRIGE = Pattern.compile("senor(es)? (presidente|magistrados|director)");
    private static final Pattern GRABANDO = Pattern.compile("grabando|doy cuenta");
    private static final Pattern INSTALA = Pattern.compile("(sera dirigida|dirigira|director de debates)");
    private static final Pattern PIDE_INFORME = Pattern.compile("relator.*informe");
    private static final Pattern ABOGADO = Pattern.compile("abogad|letrad|defensa|colegi|casilla");
    private static final Pattern PRESENTA = Pattern.compile("(abogad[oa]|defensa|representacion).{0,40}");
    private static final Pattern ACREDITA = Pattern.compile("colegi|casilla|acredit|representacion|defensa");
    private static final Pattern DEMANDANTE = Pattern.compile("demandante");
    private static final Pattern DEMANDADO = Pattern.compile("demandad[ao]");
    private static final Pattern SIN_PREGUNTAS = Pattern.compile("ningun|no,? (doctor|senor)|sin pregunta");
    private static final Pattern PREGUNTA = Pattern.compile("precision|una pregunta|una consulta");

    private record Candidato(VozAudiencia voz, RolEfectivo rol, double puntos, String motivo) {
    }

    public void sugerir(Audiencia a, List<VozAudiencia> voces, List<Intervencion> intervenciones) {
        Map<VozAudiencia, List<String>> porVoz = new IdentityHashMap<>();
        voces.forEach(v -> porVoz.put(v, new ArrayList<>()));
        for (Intervencion i : intervenciones) {
            List<String> textos = i.getVoz() == null ? null : porVoz.get(i.getVoz());
            if (textos != null) {
                textos.add(Texto.norm(Intervenciones.literal(i)));
            }
        }

        int dir = RolEfectivo.director(a);
        int jueces = a.getColegiado().size();
        List<Candidato> cand = new ArrayList<>();
        for (VozAudiencia s : voces) {
            List<String> arr = porVoz.get(s);
            if (arr.isEmpty()) {
                continue;
            }
            String t = String.join(" . ", arr);
            punto(cand, s, juez(dir), 3 * contar(t, LLAMA_RELATOR) + 2 * contar(t, CONDUCE), "conduce la audiencia");
            punto(cand, s, new RolEfectivo(RolInterviniente.RELATOR, null),
                    4 * contar(t, DA_CUENTA) + 2 * contar(t, SE_DIRIGE) * (tiene(t, GRABANDO) ? 1 : 0), "da cuenta al colegiado");
            if (dir != 0) {
                punto(cand, s, juez(0), 5 * contar(t, INSTALA) * (tiene(t, PIDE_INFORME) ? 0 : 1), "instala la audiencia");
            }
            abogado(cand, s, arr, a, LadoProcesal.DEMANDANTE, RolInterviniente.ABOGADO_DEMANDANTE, DEMANDANTE);
            abogado(cand, s, arr, a, LadoProcesal.DEMANDADO, RolInterviniente.ABOGADO_DEMANDADO, DEMANDADO);
            boolean cortas = arr.stream().allMatch(y -> Texto.contarPalabras(y) < 40);
            for (int i = 0; i < jueces; i++) {
                if (i != dir) {
                    double p = (cortas && tiene(t, SIN_PREGUNTAS) ? 1.5 : tiene(t, PREGUNTA) ? 1.2 : 0) + (i == 0 && dir != 0 ? .1 : 0);
                    punto(cand, s, juez(i), p, "responde como integrante del colegiado");
                }
            }
        }

        // El mejor puntaje primero; cada voz y cada rol se usan una sola vez
        cand.sort(Comparator.comparingDouble(Candidato::puntos).reversed());
        Set<VozAudiencia> asignadas = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<RolEfectivo> usados = new HashSet<>();
        Map<VozAudiencia, Candidato> elegido = new LinkedHashMap<>();
        for (Candidato c : cand) {
            if (asignadas.contains(c.voz()) || usados.contains(c.rol())) {
                continue;
            }
            asignadas.add(c.voz());
            usados.add(c.rol());
            elegido.put(c.voz(), c);
        }
        for (VozAudiencia v : voces) {
            Candidato c = elegido.get(v);
            v.setRolSugerido(c == null ? null : c.rol().rol());
            v.setIndiceJuezSugerido(c == null ? null : c.rol().indiceJuez());
            v.setMotivoSugerencia(c == null ? null : c.motivo());
            v.setRol(v.getRolSugerido());
            v.setIndiceJuez(v.getIndiceJuezSugerido());
            v.setConfirmada(false);
        }
    }

    private static void abogado(List<Candidato> cand, VozAudiencia s, List<String> arr, Audiencia a,
                                LadoProcesal lado, RolInterviniente rol, Pattern parte) {
        List<String> apellidos = a.getAbogados().stream()
                .filter(x -> x.getLado() == lado)
                .map(AbogadoAudiencia::getNombre)
                .flatMap(n -> Arrays.stream(Texto.norm(Texto.apellidos(n)).split(" ")))
                .filter(x -> x.length() > 3)
                .distinct()
                .toList();
        long hit = apellidos.stream()
                .filter(x -> arr.stream().anyMatch(y -> y.contains(x) && tiene(y, ABOGADO)))
                .count();
        String pres = arr.stream().filter(y -> tiene(y, PRESENTA) && tiene(y, ACREDITA)).findFirst().orElse(null);
        boolean seAcredita = pres != null && tiene(pres.substring(0, Math.min(260, pres.length())), parte);
        punto(cand, s, new RolEfectivo(rol, null), 4 * hit + (seAcredita ? 2 : 0),
                hit > 0 ? "menciona su nombre al acreditarse" : "se acredita por esa parte");
    }

    private static RolEfectivo juez(int indice) {
        return new RolEfectivo(RolInterviniente.JUEZ, indice);
    }

    private static void punto(List<Candidato> cand, VozAudiencia s, RolEfectivo rol, double p, String motivo) {
        if (p >= 1) {
            cand.add(new Candidato(s, rol, p, motivo));
        }
    }
}
