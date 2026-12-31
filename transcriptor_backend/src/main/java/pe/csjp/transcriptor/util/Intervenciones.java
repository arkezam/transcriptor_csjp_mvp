package pe.csjp.transcriptor.util;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import pe.csjp.transcriptor.entity.Correccion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.TipoActo;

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

    /**
     * Agrega a la intervención {@code a} lo que se dijo en la siguiente, {@code b}, que luego hay que borrar.
     * Quién habla y la clasificación son los de {@code a}, salvo que solo {@code b} vaya al acta o esté
     * clasificada. Se conserva lo que Relatoría escribió en cualquiera de las dos; lo que redactó la IA
     * se descarta, porque resumía solo una parte. No guarda ni renumera.
     */
    public static void unir(Intervencion a, Intervencion b) {
        String literal = Stream.of(literal(a), literal(b)).filter(s -> !s.isBlank()).collect(Collectors.joining(" "));
        String manual = Stream.of(a, b)
                .filter(i -> i.getOrigenTexto() == OrigenTexto.MANUAL && i.getTextoActa() != null)
                .map(Intervencion::getTextoActa)
                .collect(Collectors.joining("\n"));

        if (mandaLaSegunda(a.getActo(), b.getActo())) {
            a.setVoz(b.getVoz());
            a.setRolCorregido(b.getRolCorregido());
            a.setIndiceJuezCorregido(b.getIndiceJuezCorregido());
            a.setActo(b.getActo());
            a.setSeccion(b.getSeccion());
            a.setDestino(b.getDestino());
            a.setSubtipoIncidencia(b.getSubtipoIncidencia());
            a.setTurno(b.getTurno());
        }
        // Clasificación manual: si no, «Volver a clasificar» podría separar de nuevo lo que se unió
        a.setClasificacionManual(a.getActo() != TipoActo.SIN_CLASIFICAR);

        a.setPalabras(a.getPalabras() == null || b.getPalabras() == null ? null : juntar(a.getPalabras(), b.getPalabras()));
        a.setTextoLiteral(literal);
        a.setFinSeg(Math.max(a.getFinSeg(), b.getFinSeg()));
        a.setTextoActa(manual.isBlank() ? null : manual);
        a.setOrigenTexto(manual.isBlank() ? null : OrigenTexto.MANUAL);
        a.setCitas(null);
        a.setConfirmada(false);
    }

    private static boolean mandaLaSegunda(TipoActo a, TipoActo b) {
        return a.entraEnActa() != b.entraEnActa() ? b.entraEnActa()
                : a == TipoActo.SIN_CLASIFICAR && b != TipoActo.SIN_CLASIFICAR;
    }

    /** El número de grupo de una corrección es único dentro de la intervención: los de b siguen a los de a. */
    private static List<Palabra> juntar(List<Palabra> a, List<Palabra> b) {
        int desde = a.stream().filter(p -> p.correccion() != null).mapToInt(p -> p.correccion().grupo() + 1).max().orElse(0);
        List<Palabra> todas = new ArrayList<>(a);
        for (Palabra p : b) {
            Correccion c = p.correccion();
            todas.add(c == null ? p : new Palabra(p.texto(), p.inicio(), p.fin(), p.prob(),
                    new Correccion(c.grupo() + desde, c.motivo(), c.antes()), p.sinCorregir()));
        }
        return todas;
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
