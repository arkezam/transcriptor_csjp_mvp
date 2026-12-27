package pe.csjp.transcriptor.integration.intranet;

import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Abogado;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Causa;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Parte;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.TipoPlanilla;
import pe.csjp.transcriptor.util.NombresIntranet;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Junta lo que traen las planillas de un mismo día: de la programación salen los datos del
 * expediente; de la agenda, quién apela y todos los abogados con su cargo; del cuadro y la
 * relación, el informe oral y los nombres del colegiado en orden natural. Una causa se reconoce
 * por su número de expediente y su fecha. Devuelve los textos ya arreglados para el acta.
 */
public final class CombinadorPlanillas {

    /** Una causa lista para guardar. Las listas nunca son null. */
    public record CausaCombinada(LocalDate fecha, LocalTime hora, Integer orden, String expediente,
                                 String materia, String proceso, String procedencia, String resolucionApelada,
                                 List<String> colegiado, String relator, String secretario,
                                 List<ParteFinal> demandantes, List<ParteFinal> demandados, List<AbogadoFinal> abogados,
                                 Apelante apelante, Boolean informeOral, Set<TipoPlanilla> fuentes, List<String> avisos) {
    }

    public record ParteFinal(String nombre, String documento, String domicilio) {
    }

    public record AbogadoFinal(LadoProcesal lado, TipoRepresentante tipo, String nombre, String colegiatura,
                               String casillaElectronica, String casillaJudicial) {
    }

    public record Resultado(String sala, List<CausaCombinada> causas, List<String> avisos) {
    }

    /** Orden de preferencia de cada planilla para los datos que traen varias. */
    private static final List<TipoPlanilla> PREFERENCIA = List.of(
            TipoPlanilla.PROGRAMACION, TipoPlanilla.AGENDA, TipoPlanilla.CUADRO, TipoPlanilla.RELACION);

    private CombinadorPlanillas() {
    }

    public static Resultado combinar(List<PlanillaLeida> planillas) {
        List<String> avisos = new ArrayList<>();
        Set<TipoPlanilla> tipos = new LinkedHashSet<>();
        List<String> candidatos = new ArrayList<>();
        String sala = null;
        for (PlanillaLeida p : planillas) {
            tipos.add(p.tipo());
            candidatos.addAll(p.colegiado());
            if (p.relator() != null) {
                candidatos.add(p.relator());
            }
            if (sala == null) {
                sala = p.sala();
            }
        }
        List<String> colegiadoDelDia = planillas.stream()
                .sorted(Comparator.comparingInt(p -> PREFERENCIA.indexOf(p.tipo())))
                .map(PlanillaLeida::colegiado).filter(c -> !c.isEmpty()).findFirst().orElse(List.of());
        String relatorDelDia = planillas.stream().map(PlanillaLeida::relator).filter(Objects::nonNull).findFirst().orElse(null);

        // Causas agrupadas por fecha y expediente, en el orden en que aparecen
        Map<String, Map<TipoPlanilla, Causa>> grupos = new LinkedHashMap<>();
        for (PlanillaLeida p : planillas) {
            for (Causa c : p.causas()) {
                LocalDate fecha = c.fecha() != null ? c.fecha() : p.fechas().isEmpty() ? null : p.fechas().getFirst();
                if (c.expediente() == null || fecha == null) {
                    avisos.add(p.tipo().getEtiqueta() + ": una fila sin número de expediente o sin fecha se omitió.");
                    continue;
                }
                grupos.computeIfAbsent(fecha + "|" + c.expediente(), k -> new EnumMap<>(TipoPlanilla.class))
                        .putIfAbsent(p.tipo(), conFecha(c, fecha));
            }
        }

        List<CausaCombinada> causas = new ArrayList<>();
        for (Map<TipoPlanilla, Causa> g : grupos.values()) {
            causas.add(combinar(g, candidatos, colegiadoDelDia, relatorDelDia));
        }
        causas.sort(Comparator.comparing(CausaCombinada::fecha)
                .thenComparing(c -> c.hora() == null ? LocalTime.MAX : c.hora())
                .thenComparing(c -> c.orden() == null ? Integer.MAX_VALUE : c.orden()));

        if (!tipos.contains(TipoPlanilla.PROGRAMACION)) {
            avisos.add("Sin la programación de vistas (la de 25 columnas) quedan vacíos el proceso, la procedencia, "
                    + "la resolución apelada, el secretario y los DNI.");
        }
        if (!tipos.contains(TipoPlanilla.AGENDA)) {
            avisos.add("Sin la agenda no se sabe quién apela ni el cargo de cada abogado, y de la programación solo se "
                    + "separa al primer abogado de cada parte.");
        }
        return new Resultado(sala, causas, avisos);
    }

    private static CausaCombinada combinar(Map<TipoPlanilla, Causa> g, List<String> candidatos,
                                           List<String> colegiadoDelDia, String relatorDelDia) {
        List<String> avisos = new ArrayList<>();
        Causa prog = g.get(TipoPlanilla.PROGRAMACION), agenda = g.get(TipoPlanilla.AGENDA);
        Causa primera = PREFERENCIA.stream().map(g::get).filter(Objects::nonNull).findFirst().orElseThrow();

        List<String> colegiado;
        if (prog != null && !prog.colegiado().isEmpty()) {
            colegiado = prog.colegiado().stream().map(n -> NombresIntranet.persona(n, candidatos)).toList();
        } else {
            colegiado = colegiadoDelDia.stream().map(n -> NombresIntranet.persona(n, candidatos)).toList();
        }
        String relator = NombresIntranet.persona(prog != null && prog.relator() != null ? prog.relator() : relatorDelDia, candidatos);
        String secretario = prog == null ? null : NombresIntranet.persona(prog.secretario(), candidatos);

        Causa conPartes = prog != null && !(prog.demandantes().isEmpty() && prog.demandados().isEmpty()) ? prog
                : agenda != null ? agenda : primera;

        List<AbogadoFinal> abogados = abogados(prog, agenda, avisos);

        Apelante apelante = null;
        if (agenda != null) {
            boolean dte = Boolean.TRUE.equals(agenda.apelaDemandante()), ddo = Boolean.TRUE.equals(agenda.apelaDemandado());
            apelante = dte && ddo ? Apelante.AMBOS : dte ? Apelante.DEMANDANTE : ddo ? Apelante.DEMANDADO : null;
        }

        return new CausaCombinada(primera.fecha(), primero(g, Causa::hora), primero(g, Causa::orden), primera.expediente(),
                NombresIntranet.oracion(primero(g, Causa::materia)),
                NombresIntranet.proceso(primero(g, Causa::proceso)),
                NombresIntranet.procedencia(primero(g, Causa::procedencia)),
                NombresIntranet.resolucion(primero(g, Causa::resolucionApelada)),
                colegiado, relator, secretario,
                partes(conPartes.demandantes()), partes(conPartes.demandados()), abogados,
                apelante, primero(g, Causa::informeOral), g.keySet(), avisos);
    }

    /**
     * Los de la agenda (todos, con su cargo y casillas del primero), completados con la colegiatura y
     * casillas de la programación. Sin agenda, solo el primero de cada parte.
     */
    private static List<AbogadoFinal> abogados(Causa prog, Causa agenda, List<String> avisos) {
        List<Abogado> base = agenda != null ? agenda.abogados() : prog != null ? prog.abogados() : List.of();
        List<Abogado> extra = agenda != null && prog != null ? prog.abogados() : List.of();
        List<AbogadoFinal> salida = new ArrayList<>();
        for (Abogado a : base) {
            Abogado p = extra.stream()
                    .filter(x -> x.lado() == a.lado() && NombresIntranet.letras(x.nombre()).equals(NombresIntranet.letras(a.nombre())))
                    .findFirst().orElse(null);
            salida.add(new AbogadoFinal(a.lado(), a.tipo(), NombresIntranet.persona(a.nombre(), List.of()),
                    primero(a.colegiatura(), p == null ? null : p.colegiatura()),
                    primero(a.casillaElectronica(), p == null ? null : p.casillaElectronica()),
                    primero(a.casillaJudicial(), p == null ? null : p.casillaJudicial())));
        }
        if (agenda == null && prog != null && prog.otrosAbogados() != null) {
            avisos.add("La programación trae más abogados que no se pudieron separar: " + prog.otrosAbogados()
                    + ". Importa también la agenda para tenerlos a todos.");
        }
        return salida;
    }

    private static List<ParteFinal> partes(List<Parte> partes) {
        return partes.stream()
                .map(p -> new ParteFinal(NombresIntranet.parte(p.nombre(), p.documento()), p.documento(), p.domicilio()))
                .filter(p -> p.nombre() != null).toList();
    }

    private static Causa conFecha(Causa c, LocalDate fecha) {
        return c.fecha() != null ? c : new Causa(fecha, c.orden(), c.hora(), c.expediente(), c.materia(), c.proceso(),
                c.procedencia(), c.resolucionApelada(), c.colegiado(), c.relator(), c.secretario(), c.demandantes(),
                c.demandados(), c.abogados(), c.abogadosCompletos(), c.otrosAbogados(), c.apelaDemandante(),
                c.apelaDemandado(), c.informeOral());
    }

    private static <T> T primero(Map<TipoPlanilla, Causa> g, Function<Causa, T> campo) {
        for (TipoPlanilla t : PREFERENCIA) {
            Causa c = g.get(t);
            T v = c == null ? null : campo.apply(c);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static String primero(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }
}
