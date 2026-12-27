package pe.csjp.transcriptor.service.reglas;

import static pe.csjp.transcriptor.util.Etiquetas.parte;
import static pe.csjp.transcriptor.util.Texto.tiene;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRedaccion;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;
import pe.csjp.transcriptor.util.EnLetras;
import pe.csjp.transcriptor.util.Etiquetas;
import pe.csjp.transcriptor.util.Etiquetas.Cargos;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.util.Texto;

/**
 * Fórmulas fijas del acta, con la redacción de las actas de la Sala Laboral de Puno. Las arma el
 * servidor, nunca el LLM.
 */
@Component
public class RedactorFormulas {

    /** Cierre de los resúmenes e informes, como en las actas. */
    public static final String COLA = "; más detalles registrados en el audio.";
    /** Dato que falta en una fórmula: se imprime una línea para llenarlo. */
    public static final String FALTA = "________";

    private static final Set<TipoRedaccion> REQUIEREN_REDACCION =
            EnumSet.of(TipoRedaccion.INFORME, TipoRedaccion.RESUMEN, TipoRedaccion.OFICIAL);
    /** El informe de notificación termina con la constancia de inconcurrencia, sin la cola. */
    private static final Set<TipoActo> SIN_COLA = EnumSet.of(TipoActo.INFORME_NOTIFICACION);
    private static final Pattern YA_TIENE_COLA = Pattern.compile("detalles (registrados )?en (el )?audio\\W*$");
    private static final Pattern FIN_SUELTO = Pattern.compile("[\\s.;,:]+$");
    private static final Pattern AVANZADA = Pattern.compile("avanzad");
    private static final Pattern CARGA = Pattern.compile("carga procesal|numero de vistas|cantidad de vistas|audiencias programadas|vistas programadas");
    private static final Pattern CASILLA = Pattern.compile("casilla");
    private static final Pattern NLPT = Pattern.compile("nueva ley|29497|nlpt");
    private static final String SIJ = " Asimismo, se dispone que se incorpore al sistema SIJ la grabación de audio y video, "
            + "como el índice del acta respectiva.";

    private final Cargos cargos;

    /** Con los cargos por defecto (pruebas). */
    public RedactorFormulas() {
        this(Cargos.POR_DEFECTO);
    }

    @Autowired
    public RedactorFormulas(AppProperties props) {
        this(Cargos.de(props));
    }

    RedactorFormulas(Cargos cargos) {
        this.cargos = cargos;
    }

    public Cargos cargos() {
        return cargos;
    }

    /** Informe, resumen o texto oficial: hay que redactarlo (IA o Relatoría); no basta una fórmula. */
    public static boolean requiereRedaccion(TipoActo acto) {
        return REQUIEREN_REDACCION.contains(acto.getTipoRedaccion());
    }

    /** Resumen o informe: lo puede redactar el LLM si Relatoría no escribió el texto a mano. */
    public static boolean redactablePorIa(Intervencion i) {
        TipoRedaccion t = i.getActo().getTipoRedaccion();
        return (t == TipoRedaccion.RESUMEN || t == TipoRedaccion.INFORME) && i.getOrigenTexto() != OrigenTexto.MANUAL;
    }

    /** Si el acto cambió y ya no es resumen ni informe, el texto de la IA deja de servir: vuelve la fórmula. */
    public static void descartarTextoIaQueNoCorresponde(Intervencion i) {
        TipoRedaccion t = i.getActo().getTipoRedaccion();
        if (i.getOrigenTexto() == OrigenTexto.IA && t != TipoRedaccion.RESUMEN && t != TipoRedaccion.INFORME) {
            i.setTextoActa(null);
            i.setOrigenTexto(null);
            i.setCitas(null);
        }
    }

    /** Lo que irá al acta: el texto guardado (IA o Relatoría) o la fórmula. Vacío si falta redactar. */
    public String textoFinal(Audiencia a, Intervencion i, List<Intervencion> todas) {
        if (!i.getActo().entraEnActa()) {
            return "";
        }
        if (i.getTextoActa() != null) {
            return conCola(i.getActo(), i.getTextoActa());
        }
        return requiereRedaccion(i.getActo()) ? "" : formula(a, i, todas);
    }

    /**
     * Resúmenes e informes terminan con «; más detalles registrados en el audio.», como en las actas.
     * No se repite si Relatoría ya lo escribió.
     */
    static String conCola(TipoActo acto, String texto) {
        TipoRedaccion t = acto.getTipoRedaccion();
        if ((t != TipoRedaccion.RESUMEN && t != TipoRedaccion.INFORME) || SIN_COLA.contains(acto)) {
            return texto;
        }
        String s = texto.stripTrailing();
        if (s.isEmpty() || YA_TIENE_COLA.matcher(Texto.norm(s)).find()) {
            return texto;
        }
        return FIN_SUELTO.matcher(s).replaceAll("") + COLA;
    }

    /** Fórmula del acto, o "" si el acto no tiene. Informe de notificación: sirve de propuesta. */
    public String formula(Audiencia a, Intervencion i, List<Intervencion> todas) {
        LadoProcesal l = i.getDestino();
        String t = Texto.norm(Intervenciones.literal(i));
        String relator = cargos.alSenorRelator();
        return switch (i.getActo()) {
            case PEDIR_ACREDITACION -> l == null
                    ? "Dispone que ambas partes del proceso, o sus abogados, procedan a acreditarse."
                    : "Dispone que la " + parte(l) + ", o su abogado, proceda a acreditarse.";
            case PEDIR_NOTIFICACION -> "Pide informe " + relator + " sobre la notificación "
                    + (l == null ? "a las partes del proceso." : "a la " + parte(l) + ".");
            case INFORME_NOTIFICACION -> informeNotificacion(l);
            case CONTINUAR_AUDIENCIA -> "Decide llevar a cabo la audiencia con la parte asistente.";
            case PEDIR_INCIDENTES -> "Requiere " + relator + " para que informe sobre los incidentes o escritos pendientes de resolver.";
            case PEDIR_APELACION -> "Requiere " + relator + " para que informe sobre la resolución materia de apelación y la parte impugnante.";
            case TRASLADO -> "Confiere traslado sobre dicho extremo a la " + parte(l) + ".";
            case CONCEDER_PALABRA -> concederPalabra(a, i, l);
            case PREGUNTAR_MAGISTRADOS -> "Pregunta a los señores magistrados si tienen alguna intervención que realizar sobre dicho punto.";
            case RESPUESTA_JUEZ -> "Ninguna.";
            case AUTORIZA_CASILLA -> "Indica que se notifique por casilla electrónica.";
            case DIFERIR_FALLO -> diferirFallo(a, t);
            case DISPOSICION -> disposicion(a, todas);
            default -> "";
        };
    }

    /**
     * El director pide que una parte se acredite, nadie responde y pide el informe de notificación:
     * en el acta va en una sola línea.
     */
    public String acreditacionSinRespuesta(LadoProcesal l) {
        return "Dispone que la " + parte(l) + ", o su abogado, proceda a acreditarse, tras no recibir respuesta, pide informe "
                + cargos.alSenorRelator() + " sobre la notificación a la " + parte(l) + ".";
    }

    /**
     * La fórmula de notificación incluye el día y la hora del estrado: alguna parte no autorizó su
     * casilla electrónica en una sentencia de la Nueva Ley Procesal del Trabajo.
     */
    public static boolean requiereEstrado(Audiencia a, List<Intervencion> todas) {
        boolean formula = todas.stream().anyMatch(i -> i.getActo() == TipoActo.DISPOSICION && i.getTextoActa() == null);
        return formula && a.getTipoResolucion() != TipoResolucion.AUTO && esNlpt(a)
                && autorizaron(todas).size() < LadoProcesal.values().length;
    }

    private static String informeNotificacion(LadoProcesal l) {
        if (l == null) {
            return "Cumple con informar que ambas partes del proceso han sido válidamente notificadas en las casillas "
                    + "electrónicas consignadas en el expediente y que se hicieron las publicaciones que corresponden. "
                    + "Pese a ello, no han concurrido. Se deja constancia de su inconcurrencia.";
        }
        return "Indica que la " + parte(l) + " ha sido válidamente notificada en la casilla electrónica indicada en el "
                + "expediente y que se hicieron las publicaciones que corresponden. Pese a ello, no ha concurrido. "
                + "Se deja constancia de su inconcurrencia.";
    }

    private static String concederPalabra(Audiencia a, Intervencion i, LadoProcesal l) {
        Apelante ap = a.getApelante();
        boolean apelacion = i.getSeccion() == SeccionActa.APELACION;
        boolean apela = Etiquetas.apela(ap, l);
        String quien = l == null ? "a la parte que corresponde"
                : apelacion && apela && ap != Apelante.AMBOS ? "a la parte apelante" : "a la " + parte(l);
        String para;
        if (i.getTurno() == TipoActo.REPLICA) {
            para = "formule su réplica";
        } else if (i.getTurno() == TipoActo.DUPLICA) {
            para = "formule su dúplica";
        } else if (apelacion) {
            para = apela ? "exponga los agravios de su recurso de apelación" : "exponga su posición sobre los agravios expuestos";
        } else {
            para = "exponga su posición sobre dicho extremo";
        }
        return "Concede la palabra " + quien + " para que " + para + ".";
    }

    private static String diferirFallo(Audiencia a, String t) {
        boolean auto = a.getTipoResolucion() == TipoResolucion.AUTO;
        boolean avanzada = tiene(t, AVANZADA);
        boolean carga = tiene(t, CARGA);
        StringBuilder s = new StringBuilder("Informa que");
        if (avanzada || carga) {
            s.append(", debido a ");
            if (carga) {
                s.append("la carga procesal y al conjunto de audiencias programadas para el día de la fecha");
            }
            if (avanzada) {
                s.append(carga ? " y a " : "").append("lo avanzado de la hora");
            }
            s.append(',');
        }
        s.append(auto ? " se diferirá la emisión del auto de vista, el cual se dictará dentro del plazo de ley"
                : " se diferirá el fallo de la sentencia de vista, la cual se dictará dentro del plazo de ley");
        if (tiene(t, CASILLA)) {
            s.append(abogadosPresentes(a) == 1
                    ? "; asimismo, pregunta al abogado(a) si autoriza se le notifique únicamente mediante su casilla electrónica"
                    : "; asimismo, pregunta a los abogados si autorizan se les notifique únicamente mediante su casilla electrónica");
        }
        return s.append('.').toString();
    }

    /**
     * Casilla electrónica para quien la autorizó en audiencia. En la Nueva Ley Procesal del Trabajo,
     * al resto se le notifica por estrado el día y la hora que fija la Sala.
     */
    private static String disposicion(Audiencia a, List<Intervencion> todas) {
        if (a.getTipoResolucion() == TipoResolucion.AUTO) {
            return "SE DISPONE que la resolución a emitirse se notificará a las partes conforme a los plazos y mecanismos "
                    + "establecidos en la ley." + SIJ;
        }
        Set<LadoProcesal> autorizaron = autorizaron(todas);
        List<LadoProcesal> si = List.of(LadoProcesal.values()).stream().filter(autorizaron::contains).toList();
        List<LadoProcesal> no = List.of(LadoProcesal.values()).stream().filter(x -> !autorizaron.contains(x)).toList();
        StringBuilder s = new StringBuilder();
        if (!esNlpt(a)) {
            if (!si.isEmpty()) {
                s.append("Estando a lo autorizado, SE DISPONE que la resolución a emitirse se notificará ")
                        .append(si.size() > 1 ? "a ambas partes únicamente en sus casillas electrónicas"
                                : "a la " + parte(si.getFirst()) + " únicamente en su casilla electrónica").append('.');
            }
            if (!no.isEmpty()) {
                s.append(si.isEmpty() ? "SE DISPONE que la resolución a emitirse se notificará a las partes conforme a ley."
                        : " Respecto de la " + parte(no.getFirst()) + ", la notificación se realizará conforme a ley.");
            }
            return s.append(SIJ).toString();
        }
        if (!si.isEmpty()) {
            s.append("Si bien el artículo 33 de la Nueva Ley Procesal del Trabajo indica que la sentencia se debe notificar ")
                    .append("por estrado, se prescinde de dicha forma de notificación en razón a lo expresado por ")
                    .append(si.size() > 1 ? "las partes" : "la parte")
                    .append(" y SE DISPONE que la resolución a emitirse se notificará únicamente ")
                    .append(si.size() > 1 ? "a las casillas electrónicas de ambas partes" : "a la casilla electrónica de la " + parte(si.getFirst()))
                    .append('.');
            if (!no.isEmpty()) {
                s.append(" En cuanto a la ").append(parte(no.getFirst())).append(", se deberá notificar por ESTRADO, este acto se realizará ")
                        .append(cuando(a)).append(" a fin de que se aproxime a Secretaría para que recabe una copia de la ")
                        .append("sentencia bajo apremio de tenérsele por notificada.");
            }
        } else {
            s.append("Conforme al artículo 33 de la Nueva Ley Procesal del Trabajo, la sentencia se notificará por ESTRADO; ")
                    .append("este acto se realizará ").append(cuando(a)).append(" a ambas partes a fin de que se aproximen a ")
                    .append("Secretaría para que recaben una copia de la sentencia bajo apremio de tenérseles por notificadas.");
        }
        return s.append(SIJ).toString();
    }

    /** «el día miércoles 25 de noviembre del año dos mil veintiséis a las cuatro de la tarde». */
    private static String cuando(Audiencia a) {
        String dia = a.getFechaEstrado() == null ? FALTA : EnLetras.fechaEstrado(a.getFechaEstrado());
        String hora = a.getHoraEstrado() == null ? "las " + FALTA : EnLetras.horaEstrado(a.getHoraEstrado());
        return "el día " + dia + " a " + hora;
    }

    private static Set<LadoProcesal> autorizaron(List<Intervencion> todas) {
        return todas.stream()
                .filter(k -> k.getActo() == TipoActo.AUTORIZA_CASILLA)
                .map(RolEfectivo::de)
                .filter(Objects::nonNull)
                .map(RolEfectivo::lado)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static int abogadosPresentes(Audiencia a) {
        Asistencia as = a.getAsistencia();
        if (as == null) {
            return 0;
        }
        return (Boolean.TRUE.equals(as.getAbogadoDemandante()) ? 1 : 0) + (Boolean.TRUE.equals(as.getAbogadoDemandado()) ? 1 : 0);
    }

    static boolean esNlpt(Audiencia a) {
        return a.getExpediente() != null && tiene(Texto.norm(a.getExpediente().getProceso()), NLPT);
    }
}
