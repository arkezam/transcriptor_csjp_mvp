package pe.csjp.transcriptor.service.reglas;

import static pe.csjp.transcriptor.entity.enums.TipoActo.*;
import static pe.csjp.transcriptor.util.Texto.tiene;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.util.RolEfectivo.Grupo;
import pe.csjp.transcriptor.util.Texto;

/**
 * Clasificación de actos por reglas (la del prototipo SIRA). Corre al confirmar las voces y no
 * necesita el LLM: deja una base que Relatoría corrige o que el análisis con IA mejora.
 */
@Component
public class ClasificadorActos {

    /** Los de la especificación de actas (apersonamiento con sus variantes, desistimiento, arancel…). */
    public static final List<String> SUBTIPOS_INCIDENCIA = List.of(
            "Apersonamiento", "Designación de procurador", "Sucesor procesal", "Nulidad de notificación", "Medios de prueba",
            "Desistimiento", "Apelación sin efecto suspensivo", "Sustracción de la materia", "Arancel judicial", "Otros");

    private static final Set<TipoActo> NO_CORTAN = EnumSet.of(OMITIR, SIN_CLASIFICAR, INSTALACION, CIERRE);
    private static final int PALABRAS_PARA_DIVIDIR = 14;

    // Director de debates o presidente
    private static final Pattern RELATOR = p("relator");
    private static final Pattern NOTIFICACION = p("notificaci");
    private static final Pattern INCIDENTES = p("(incidente|incidencia|escritos? pendiente)");
    private static final Pattern APELACION = p("(apelacion|apelada|impugna|venida en grado)");
    private static final Pattern DISPONE_NOTIFICAR = p("(se dispone|disponemos|dispone que).*notifi[cq]");
    private static final Pattern DIFIERE = p("diferi|fallo.*(plazo|posterior)|dentro del plazo de ley");
    private static final Pattern EMITE_RESOLUCION = p("(siguiente|emitir|emite|expedir|dictar).{0,30}resolucion|dado cuenta|tengase por");
    private static final Pattern CIERRA = p("(damos|dando|se da) por (concluid|terminad)|se cierra|por concluida");
    private static final Pattern CONSULTA_MAGISTRADOS = p("(magistrad|senores jueces|colegas|doctores).{0,80}(pregunta|intervencion|consulta)|(alguna (pregunta|intervencion))");
    private static final Pattern TRASLADA = p("traslado");
    private static final Pattern DA_PALABRA = p("uso de la palabra|tiene la palabra|palabra (al|a la)|(replica|duplica)");
    private static final Pattern ACREDITARSE = p("acredit(arse|en|ense|acion|e)");
    private static final Pattern CONTINUA = p("(llevar a cabo|continuar|proseguir|continuamos|proseguimos|se continua).{0,60}(parte (asistente|presente|que asist|concurrente)|con la parte|con quien)");
    private static final Pattern INSTALA = p("instal|vista de la causa|sera dirigida|director de debates");
    private static final Pattern NINGUNA_AL_INICIO = p("^(ningun|no\\b)");
    private static final Pattern SE_DISPONE = p("se dispone|disponemos");
    // Juez
    private static final Pattern SIN_PREGUNTAS = p("ningun|sin pregunta|no tengo|no,? (doctor|senor)");
    private static final Pattern PREGUNTA = p("\\?|pregunt|precis|cuanto|cual|por que");
    // Relator
    private static final Pattern GRABACION = p("grabando|grabacion");
    private static final Pattern NOTIFIC = p("notific");
    private static final Pattern MATERIA_APELACION = p("materia de apelacion");
    // Abogado o parte
    private static final Pattern AUTORIZA = p("autoriz|conforme|de acuerdo|casilla|no hay inconveniente|\\bsi\\b");
    private static final Pattern SE_ACREDITA = p("abogad|colegi|casilla|represent|defensa|dni|identific");
    // Destino y turno
    private static final Pattern DEMANDANTE = p("demandante");
    private static final Pattern DEMANDAD = p("demandad");
    private static final Pattern APELANTE = p("apelante");
    private static final Pattern DUPLICA_P = p("duplica");
    private static final Pattern REPLICA_P = p("replica");
    // Subtipo de incidencia
    private static final Pattern APERSONA = p("apersona|subroga|delega");
    private static final Pattern PROCURADOR = p("procurador");
    private static final Pattern SUCESOR = p("sucesor|sucesion procesal");
    private static final Pattern DESISTE = p("desist");
    private static final Pattern SUSTRACCION = p("sustraccion de la materia");
    private static final Pattern ARANCEL = p("arancel|tasa judicial");
    private static final Pattern NULIDAD = p("nulidad");
    private static final Pattern PRUEBA = p("prueba|probatori");
    private static final Pattern SUSPENSIVO = p("efecto suspensivo|diferida");

    private static final Pattern FIN_ORACION = p("[.?!]$");

    /** Lo que se sabe de la audiencia hasta la intervención que se clasifica. */
    static final class Contexto {
        SeccionActa sec;
        TipoActo ultimo;
        TipoActo turno;
        LadoProcesal dest;
    }

    /**
     * Clasifica todas las intervenciones que Relatoría no clasificó a mano. Puede dividir turnos largos
     * del director que contienen varios actos: inserta las partes nuevas en la lista y las devuelve,
     * sin guardar. También completa la asistencia que nadie marcó, según las voces presentes.
     */
    public List<Intervencion> clasificar(Audiencia a, List<Intervencion> lista) {
        int dir = RolEfectivo.director(a);
        List<Intervencion> nuevas = dividirTurnosDelDirector(lista, dir);
        Intervenciones.renumerar(lista);

        Contexto ctx = new Contexto();
        for (int x = 0; x < lista.size(); x++) {
            Intervencion i = lista.get(x);
            String crudo = Intervenciones.literal(i);
            String t = Texto.norm(crudo);
            boolean manual = i.isClasificacionManual();
            if (!manual) {
                i.setDestino(null);
                i.setTurno(null);
                i.setSubtipoIncidencia(null);
            }
            TipoActo ac = manual ? i.getActo() : detectar(RolEfectivo.grupo(RolEfectivo.de(i), dir), crudo, ctx);
            i.setActo(ac);
            SeccionActa secActo = ac.getSeccionPorDefecto();
            if (secActo != null && ac != RESOLUCION) {
                ctx.sec = secActo;
            }
            if (!manual || i.getSeccion() == null) {
                i.setSeccion(ac == RESOLUCION
                        ? Objects.requireNonNullElse(ctx.sec, SeccionActa.INCIDENCIAS)
                        : secActo != null ? secActo : Objects.requireNonNullElse(ctx.sec, SeccionActa.ACREDITACION));
            }
            if (ac == CONCEDER_PALABRA || ac == TRASLADO || ac == PEDIR_NOTIFICACION) {
                if (i.getDestino() == null) {
                    LadoProcesal d = destinoEnTexto(t, a.getApelante());
                    i.setDestino(d != null ? d : ac != PEDIR_NOTIFICACION ? ladoDelSiguienteAbogado(lista, x, dir) : null);
                }
                ctx.turno = tiene(t, DUPLICA_P) ? DUPLICA : tiene(t, REPLICA_P) ? REPLICA : ARGUMENTO;
                if (i.getTurno() == null) {
                    i.setTurno(ctx.turno);
                }
                ctx.dest = i.getDestino();
            }
            if (ac == PEDIR_ACREDITACION && i.getDestino() == null) {
                // «Que acredite la parte demandante»: por partes. Si nombra a las dos o a ninguna, es a ambas
                i.setDestino(destinoEnTexto(t, null));
                ctx.dest = i.getDestino();
            }
            if (ac == INFORME_NOTIFICACION && i.getDestino() == null) {
                i.setDestino(ctx.dest);
            }
            if (ac == INFORME_INCIDENTE && i.getSubtipoIncidencia() == null) {
                i.setSubtipoIncidencia(subtipo(t));
            }
            if (ac != OMITIR && ac != SIN_CLASIFICAR) {
                ctx.ultimo = ac;
            }
        }
        completarAsistencia(a, lista);
        return nuevas;
    }

    /** Acto de una intervención según quién habla, lo que dice y lo que pasó antes. */
    TipoActo detectar(Grupo gr, String crudo, Contexto ctx) {
        String t = Texto.norm(crudo);
        int n = Texto.contarPalabras(t);
        switch (gr) {
            case DIRECTOR, PRESIDENTE -> {
                if (tiene(t, RELATOR) && tiene(t, NOTIFICACION)) return PEDIR_NOTIFICACION;
                if (tiene(t, INCIDENTES)) return PEDIR_INCIDENTES;
                if (tiene(t, RELATOR) && tiene(t, APELACION)) return PEDIR_APELACION;
                if (tiene(t, DISPONE_NOTIFICAR)) return DISPOSICION;
                if (tiene(t, DIFIERE)) return DIFERIR_FALLO;
                if (tiene(t, EMITE_RESOLUCION)) return RESOLUCION;
                if (tiene(t, CIERRA)) return CIERRE;
                if (tiene(t, CONSULTA_MAGISTRADOS)) return PREGUNTAR_MAGISTRADOS;
                if (tiene(t, TRASLADA)) return TRASLADO;
                if (tiene(t, DA_PALABRA)) return CONCEDER_PALABRA;
                if (tiene(t, CONTINUA) && (ctx.sec == null || ctx.sec == SeccionActa.ACREDITACION)) return CONTINUAR_AUDIENCIA;
                if (tiene(t, ACREDITARSE) && ctx.sec != SeccionActa.APELACION) return PEDIR_ACREDITACION;
                if (tiene(t, INSTALA)) return INSTALACION;
                if (gr == Grupo.PRESIDENTE && tiene(t, NINGUNA_AL_INICIO)) return RESPUESTA_JUEZ;
                return n <= 14 ? OMITIR : SIN_CLASIFICAR;
            }
            case JUEZ -> {
                if (tiene(t, SIN_PREGUNTAS) && n < 15) return RESPUESTA_JUEZ;
                if (tiene(t, PREGUNTA) && n > 5) return PREGUNTA_JUEZ;
                return n <= 8 ? OMITIR : SIN_CLASIFICAR;
            }
            case RELATOR -> {
                // «Se está grabando…»: es parte de la instalación, va en el contorno
                if (tiene(t, GRABACION)) return INSTALACION;
                if (ctx.ultimo == PEDIR_NOTIFICACION || (ctx.sec == SeccionActa.ACREDITACION && tiene(t, NOTIFIC) && n > 8)) return INFORME_NOTIFICACION;
                if (ctx.ultimo == PEDIR_APELACION || tiene(t, MATERIA_APELACION)) return INFORME_APELACION;
                if (ctx.ultimo == PEDIR_INCIDENTES) return INFORME_INCIDENTE;
                return n <= 14 ? OMITIR : SIN_CLASIFICAR;
            }
            case ABOGADO, PARTE -> {
                if (ctx.sec == SeccionActa.EMISION && tiene(t, AUTORIZA)) return AUTORIZA_CASILLA;
                if ((ctx.sec == null || ctx.sec == SeccionActa.ACREDITACION) && tiene(t, SE_ACREDITA)) return ACREDITACION_PARTE;
                if (ctx.ultimo == PREGUNTA_JUEZ) return RESPUESTA;
                if (n <= 8) return OMITIR;
                return ctx.turno != null ? ctx.turno : ARGUMENTO;
            }
            // Tramo sin voz: si es largo, que Relatoría lo mire en vez de omitirlo
            case DESCONOCIDO -> {
                return n <= 8 ? OMITIR : SIN_CLASIFICAR;
            }
            default -> {
                return OMITIR;
            }
        }
    }

    /**
     * Un turno del director puede contener varios actos («Se corre traslado… Tiene la palabra…»):
     * se corta por oraciones cuando cambia el acto.
     */
    private List<Intervencion> dividirTurnosDelDirector(List<Intervencion> lista, int dir) {
        List<Intervencion> nuevas = new ArrayList<>();
        for (int x = 0; x < lista.size(); x++) {
            Intervencion i = lista.get(x);
            List<Palabra> palabras = i.getPalabras();
            if (i.isClasificacionManual() || palabras == null || palabras.size() < PALABRAS_PARA_DIVIDIR
                    || RolEfectivo.grupo(RolEfectivo.de(i), dir) != Grupo.DIRECTOR) {
                continue;
            }
            List<Palabra> todas = List.copyOf(palabras);
            List<int[]> oraciones = new ArrayList<>();
            int inicio = 0;
            for (int k = 0; k < todas.size(); k++) {
                if (tiene(todas.get(k).texto(), FIN_ORACION) || k == todas.size() - 1) {
                    oraciones.add(new int[]{inicio, k + 1});
                    inicio = k + 1;
                }
            }
            TipoActo prev = null;
            Intervencion base = i;
            int inicioBase = 0;
            for (int[] o : oraciones) {
                String oracion = Intervenciones.unir(todas.subList(o[0], o[1]));
                TipoActo ac = detectar(Grupo.DIRECTOR, oracion, new Contexto());
                if (NO_CORTAN.contains(ac)) {
                    continue;
                }
                boolean junta = (prev == DIFERIR_FALLO && ac == DISPOSICION && !tiene(Texto.norm(oracion), SE_DISPONE))
                        || (prev == RESOLUCION && ac != PEDIR_APELACION && ac != PEDIR_INCIDENTES);
                if (prev != null && ac != prev && !junta && o[0] > inicioBase) {
                    Intervencion nueva = Intervenciones.dividir(base, o[0] - inicioBase);
                    lista.add(lista.indexOf(base) + 1, nueva);
                    nuevas.add(nueva);
                    base = nueva;
                    inicioBase = o[0];
                    x = lista.indexOf(nueva);
                    prev = ac;
                } else if (!junta) {
                    prev = ac;
                }
            }
        }
        return nuevas;
    }

    private static LadoProcesal destinoEnTexto(String t, Apelante apelante) {
        boolean dte = tiene(t, DEMANDANTE);
        boolean ddo = tiene(t, DEMANDAD);
        if (dte && !ddo) {
            return LadoProcesal.DEMANDANTE;
        }
        if (ddo && !dte) {
            return LadoProcesal.DEMANDADO;
        }
        if (tiene(t, APELANTE) && apelante != null && apelante != Apelante.AMBOS) {
            return LadoProcesal.valueOf(apelante.name());
        }
        return null;
    }

    /** Si el director no dice a quién da la palabra, es a quien habla después. */
    private static LadoProcesal ladoDelSiguienteAbogado(List<Intervencion> lista, int x, int dir) {
        for (int k = x + 1; k < Math.min(lista.size(), x + 6); k++) {
            RolEfectivo r = RolEfectivo.de(lista.get(k));
            if (RolEfectivo.grupo(r, dir) == Grupo.ABOGADO) {
                return r.lado();
            }
        }
        return null;
    }

    private static String subtipo(String t) {
        if (tiene(t, SUCESOR)) return "Sucesor procesal";
        if (tiene(t, PROCURADOR) && tiene(t, APERSONA)) return "Designación de procurador";
        if (tiene(t, APERSONA)) return "Apersonamiento";
        if (tiene(t, SUSTRACCION)) return "Sustracción de la materia";
        if (tiene(t, ARANCEL)) return "Arancel judicial";
        if (tiene(t, DESISTE)) return "Desistimiento";
        if (tiene(t, NULIDAD)) return "Nulidad de notificación";
        if (tiene(t, PRUEBA)) return "Medios de prueba";
        if (tiene(t, SUSPENSIVO)) return "Apelación sin efecto suspensivo";
        return "Otros";
    }

    /** Solo lo que Relatoría no marcó: presente si alguna voz confirmada tiene ese rol. */
    private static void completarAsistencia(Audiencia a, List<Intervencion> lista) {
        Set<RolInterviniente> presentes = lista.stream()
                .map(RolEfectivo::de)
                .filter(Objects::nonNull)
                .map(RolEfectivo::rol)
                .collect(Collectors.toSet());
        Asistencia as = a.getAsistencia();
        if (as == null) {
            as = new Asistencia();
            a.setAsistencia(as);
        }
        if (as.getAbogadoDemandante() == null) as.setAbogadoDemandante(presentes.contains(RolInterviniente.ABOGADO_DEMANDANTE));
        if (as.getDemandante() == null) as.setDemandante(presentes.contains(RolInterviniente.DEMANDANTE));
        if (as.getAbogadoDemandado() == null) as.setAbogadoDemandado(presentes.contains(RolInterviniente.ABOGADO_DEMANDADO));
        if (as.getDemandado() == null) as.setDemandado(presentes.contains(RolInterviniente.DEMANDADO));
    }

    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }
}
