package pe.csjp.transcriptor.util;

import java.util.List;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;

/**
 * Mínimo y máximo de hablantes para la diarización, a partir de los convocados.
 * Una vista típica tiene 3 jueces, relator y 2 abogados; el máximo deja margen para las partes,
 * la secretaría y una voz extra (ruido, otra persona).
 */
public record RangoHablantes(int minimo, int maximo) {

    private static final int JUECES_POR_DEFECTO = 3;
    private static final int FUNCIONARIOS = 2; // relator y secretaría
    private static final int VOZ_EXTRA = 1;
    private static final int MINIMO = 3;       // director de debates, relator y un abogado

    public static RangoHablantes de(Audiencia a) {
        int jueces = a.getColegiado().isEmpty() ? JUECES_POR_DEFECTO : a.getColegiado().size();
        Asistencia asis = a.getAsistencia() == null ? new Asistencia() : a.getAsistencia();
        List<ParteProcesal> partes = a.getExpediente().getPartes();
        List<AbogadoAudiencia> abogados = a.getAbogados();

        int maximo = jueces + FUNCIONARIOS + VOZ_EXTRA
                + abogados(abogados, LadoProcesal.DEMANDANTE, asis.getAbogadoDemandante())
                + abogados(abogados, LadoProcesal.DEMANDADO, asis.getAbogadoDemandado())
                + partes(partes, LadoProcesal.DEMANDANTE, asis.getDemandante())
                + partes(partes, LadoProcesal.DEMANDADO, asis.getDemandado());
        return new RangoHablantes(Math.min(MINIMO, maximo), maximo);
    }

    /** Ausente: 0. Presente o sin marcar: los registrados, al menos 1. */
    private static int abogados(List<AbogadoAudiencia> lista, LadoProcesal lado, Boolean asiste) {
        if (Boolean.FALSE.equals(asiste)) {
            return 0;
        }
        return (int) Math.max(1, lista.stream().filter(x -> x.getLado() == lado).count());
    }

    /** Las partes rara vez hablan: presente cuenta a todas; sin marcar, 1; ausente, 0. */
    private static int partes(List<ParteProcesal> lista, LadoProcesal lado, Boolean asiste) {
        if (Boolean.FALSE.equals(asiste)) {
            return 0;
        }
        if (asiste == null) {
            return 1;
        }
        return (int) Math.max(1, lista.stream().filter(p -> p.getLado() == lado).count());
    }
}
