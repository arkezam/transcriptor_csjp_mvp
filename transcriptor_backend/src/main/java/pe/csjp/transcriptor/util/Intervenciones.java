package pe.csjp.transcriptor.util;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Palabra;

/** Texto literal, división y numeración de intervenciones. */
public final class Intervenciones {

    private Intervenciones() {
    }

    /** Lo que se dijo: el texto literal o, si falta, las palabras unidas. */
    public static String literal(Intervencion i) {
        if (i.getTextoLiteral() != null) {
            return i.getTextoLiteral();
        }
        return i.getPalabras() == null ? "" : unir(i.getPalabras());
    }

    public static String unir(List<Palabra> palabras) {
        return palabras.stream().map(Palabra::texto).collect(Collectors.joining(" "));
    }

    /**
     * Corta la intervención antes de la palabra k. La original conserva su clasificación y su texto;
     * la nueva queda sin clasificar. No guarda ni renumera.
     */
    public static Intervencion dividir(Intervencion i, int k) {
        List<Palabra> p = i.getPalabras();
        if (p == null || k <= 0 || k >= p.size()) {
            throw new IllegalArgumentException("No se puede dividir en la palabra " + k);
        }
        List<Palabra> antes = new ArrayList<>(p.subList(0, k));
        List<Palabra> despues = new ArrayList<>(p.subList(k, p.size()));

        Intervencion j = new Intervencion();
        j.setAudiencia(i.getAudiencia());
        j.setOrden(i.getOrden());
        j.setVoz(i.getVoz());
        j.setRolCorregido(i.getRolCorregido());
        j.setIndiceJuezCorregido(i.getIndiceJuezCorregido());
        j.setInicioSeg(despues.getFirst().inicio());
        j.setFinSeg(i.getFinSeg());
        j.setPalabras(despues);
        j.setTextoLiteral(unir(despues));

        i.setPalabras(antes);
        i.setFinSeg(antes.getLast().fin());
        i.setTextoLiteral(unir(antes));
        return j;
    }

    /** orden = 1, 2, 3… según la posición en la lista. */
    public static void renumerar(List<Intervencion> lista) {
        for (int n = 0; n < lista.size(); n++) {
            if (lista.get(n).getOrden() != n + 1) {
                lista.get(n).setOrden(n + 1);
            }
        }
    }
}
