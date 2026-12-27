package pe.csjp.transcriptor.util;

import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;

/** Quién habla en una intervención: la corrección de Relatoría o, si no hay, el rol de la voz. */
public record RolEfectivo(RolInterviniente rol, Integer indiceJuez) {

    /** Grupo para las reglas: el director de debates y el presidente conducen la audiencia. */
    public enum Grupo { DIRECTOR, PRESIDENTE, JUEZ, RELATOR, SECRETARIO, ABOGADO, PARTE, OTRO, DESCONOCIDO }

    public static RolEfectivo de(Intervencion i) {
        if (i.getRolCorregido() != null) {
            return new RolEfectivo(i.getRolCorregido(), i.getIndiceJuezCorregido());
        }
        VozAudiencia v = i.getVoz();
        return v == null || v.getRol() == null ? null : new RolEfectivo(v.getRol(), v.getIndiceJuez());
    }

    /** Quién dirige el debate; si Relatoría no lo marcó, el primer integrante (como en el prototipo). */
    public static int director(Audiencia a) {
        Integer d = a.indiceDirector();
        return d != null ? d : a.getColegiado().size() > 1 ? 1 : 0;
    }

    public static Grupo grupo(RolEfectivo r, int director) {
        if (r == null) {
            return Grupo.DESCONOCIDO;
        }
        return switch (r.rol()) {
            case JUEZ -> {
                int i = r.indiceJuez() == null ? -1 : r.indiceJuez();
                yield i == director ? Grupo.DIRECTOR : i == 0 ? Grupo.PRESIDENTE : Grupo.JUEZ;
            }
            case RELATOR -> Grupo.RELATOR;
            case SECRETARIO -> Grupo.SECRETARIO;
            case ABOGADO_DEMANDANTE, ABOGADO_DEMANDADO -> Grupo.ABOGADO;
            case DEMANDANTE, DEMANDADO -> Grupo.PARTE;
            case OTRO -> Grupo.OTRO;
        };
    }

    public LadoProcesal lado() {
        return switch (rol) {
            case ABOGADO_DEMANDANTE, DEMANDANTE -> LadoProcesal.DEMANDANTE;
            case ABOGADO_DEMANDADO, DEMANDADO -> LadoProcesal.DEMANDADO;
            default -> null;
        };
    }
}
