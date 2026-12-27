package pe.csjp.transcriptor.service.reglas;

import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.util.Texto;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Qué abogados de una parte van en su bloque de acreditación. La intranet puede traer a todos los
 * abogados de una procuraduría y solo uno se presenta: manda lo que marcó Relatoría; si no marcó
 * nada, se busca a cada uno (por nombre, colegiatura o casilla) en lo que se dijo al acreditarse.
 */
public final class AbogadosPresentes {

    /** Si hay más candidatos que esto y no se puede deducir, va solo el primero y se avisa. */
    static final int MAX_SIN_DEDUCIR = 2;

    /**
     * @param dudoso true si no se pudo saber quién asistió entre varios: Relatoría debe marcarlo
     */
    public record Seleccion(List<AbogadoAudiencia> abogados, boolean dudoso) {
    }

    private AbogadosPresentes() {
    }

    public static Seleccion de(Audiencia a, LadoProcesal lado, List<Intervencion> lista) {
        List<AbogadoAudiencia> delLado = a.getAbogados().stream().filter(x -> x.getLado() == lado)
                .sorted(Comparator.comparingInt(AbogadoAudiencia::getOrden)).toList();
        List<AbogadoAudiencia> marcados = delLado.stream().filter(x -> Boolean.TRUE.equals(x.getAsistio())).toList();
        if (!marcados.isEmpty()) {
            return new Seleccion(marcados, false);
        }
        List<AbogadoAudiencia> posibles = delLado.stream().filter(x -> !Boolean.FALSE.equals(x.getAsistio())).toList();
        if (posibles.size() <= 1) {
            return new Seleccion(posibles, false);
        }
        String dicho = Texto.norm(lista.stream()
                .filter(i -> i.getActo() == TipoActo.ACREDITACION_PARTE)
                .map(i -> i.getTextoLiteral() == null ? "" : i.getTextoLiteral())
                .collect(Collectors.joining(" ")));
        List<AbogadoAudiencia> nombrados = dicho.isBlank() ? List.of()
                : posibles.stream().filter(x -> nombrado(x, dicho)).toList();
        if (!nombrados.isEmpty()) {
            return new Seleccion(nombrados, false);
        }
        return posibles.size() <= MAX_SIN_DEDUCIR ? new Seleccion(posibles, false)
                : new Seleccion(List.of(posibles.getFirst()), true);
    }

    /** Dos palabras de su nombre, o su colegiatura o casilla, aparecen en lo dicho. */
    static boolean nombrado(AbogadoAudiencia x, String dicho) {
        Set<String> palabras = Set.of(dicho.split("[^\\p{L}\\p{N}]+"));
        long coinciden = Arrays.stream(Texto.norm(x.getNombre()).split("[^\\p{L}]+"))
                .filter(p -> p.length() >= 4 && palabras.contains(p)).distinct().count();
        if (coinciden >= 2) {
            return true;
        }
        return numeroDicho(x.getColegiatura(), palabras) || numeroDicho(x.getCasillaElectronica(), palabras);
    }

    private static boolean numeroDicho(String numero, Set<String> palabras) {
        if (numero == null) {
            return false;
        }
        String n = numero.replaceAll("\\D", "");
        return n.length() >= 3 && palabras.contains(n);
    }
}
