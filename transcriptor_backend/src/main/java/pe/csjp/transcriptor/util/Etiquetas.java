package pe.csjp.transcriptor.util;

import java.util.List;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;

/**
 * Cómo se nombra a quien habla en el acta, como en las actas de la Sala Laboral de Puno:
 * «Director de debates», «Relator de la Sala», «Abogado(a) de la parte demandada (apelante)»,
 * «Señor Juez superior Apaza Gonzales». Con conNombres=false no incluye apellidos: es lo que recibe el LLM.
 */
public final class Etiquetas {

    private Etiquetas() {
    }

    /** Cómo nombra el acta al relator y al secretario (no se deduce del nombre: es configuración). */
    public record Cargos(boolean relatorEnFemenino, boolean secretarioEnFemenino) {

        public static final Cargos POR_DEFECTO = new Cargos(false, true);

        public static Cargos de(AppProperties p) {
            return p.acta() == null ? POR_DEFECTO
                    : new Cargos(p.acta().relatorEnFemenino(), p.acta().secretarioEnFemenino());
        }

        /** «Relator de la Sala». */
        public String relatorDeSala() {
            return relatorEnFemenino ? "Relatora de la Sala" : "Relator de la Sala";
        }

        /** «al señor relator». */
        public String alSenorRelator() {
            return relatorEnFemenino ? "a la señora relatora" : "al señor relator";
        }

        /** «del relator». */
        public String delRelator() {
            return relatorEnFemenino ? "de la relatora" : "del relator";
        }

        /** «Secretaria de Sala». */
        public String secretarioDeSala() {
            return secretarioEnFemenino ? "Secretaria de Sala" : "Secretario de Sala";
        }

        /** «de la secretaria de Sala». */
        public String delSecretario() {
            return secretarioEnFemenino ? "de la secretaria de Sala" : "del secretario de Sala";
        }
    }

    public static String hablante(Audiencia a, RolEfectivo r, boolean conNombres) {
        return hablante(a, r, conNombres, Cargos.POR_DEFECTO);
    }

    public static String hablante(Audiencia a, RolEfectivo r, boolean conNombres, Cargos cargos) {
        if (r == null) {
            return "Voz sin identificar";
        }
        LadoProcesal lado = r.lado();
        return switch (r.rol()) {
            case JUEZ -> juez(a, r.indiceJuez(), conNombres);
            case RELATOR -> cargos.relatorDeSala();
            case SECRETARIO -> cargos.secretarioDeSala();
            case ABOGADO_DEMANDANTE, ABOGADO_DEMANDADO -> "Abogado(a) de la " + parte(lado) + apelante(a.getApelante(), lado);
            case DEMANDANTE, DEMANDADO -> "Parte " + (lado == LadoProcesal.DEMANDANTE ? "demandante" : "demandada")
                    + apelante(a.getApelante(), lado);
            case OTRO -> "Voz sin identificar";
        };
    }

    /** «parte demandante», «parte demandada». */
    public static String parte(LadoProcesal lado) {
        if (lado == null) {
            return "parte que corresponde";
        }
        return lado == LadoProcesal.DEMANDANTE ? "parte demandante" : "parte demandada";
    }

    /** true si ese lado apeló (también cuando apelan ambos). */
    public static boolean apela(Apelante apelante, LadoProcesal lado) {
        return lado != null && apelante != null && (apelante == Apelante.AMBOS || apelante.name().equals(lado.name()));
    }

    private static String juez(Audiencia a, Integer indice, boolean conNombres) {
        int i = indice == null ? -1 : indice;
        if (i == RolEfectivo.director(a)) {
            return "Director de debates";
        }
        List<MiembroColegiado> c = a.getColegiado();
        if (conNombres && i >= 0 && i < c.size() && c.get(i).getNombre() != null && !c.get(i).getNombre().isBlank()) {
            return "Señor Juez superior " + Texto.apellidos(c.get(i).getNombre());
        }
        return i == 0 ? "Señor Juez superior (presidente)" : "Señor Juez superior";
    }

    /** El rol de apelante sale del expediente, no del modelo. */
    private static String apelante(Apelante apelante, LadoProcesal lado) {
        return apela(apelante, lado) ? " (apelante)" : "";
    }
}
