package pe.csjp.transcriptor.service.reglas;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.util.Texto;

/**
 * Control de una redacción contra su fuente (la del prototipo SIRA): cifras y nombres propios
 * que no están ni en lo que se dijo ni en el expediente. No decide: avisa a Relatoría.
 */
@Component
public class VerificadorFuente {

    private static final List<String> UNI = List.of("cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho",
            "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve",
            "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis", "veintisiete",
            "veintiocho", "veintinueve");
    private static final Map<Integer, String> DEC = Map.of(3, "treinta", 4, "cuarenta", 5, "cincuenta", 6, "sesenta",
            7, "setenta", 8, "ochenta", 9, "noventa");
    private static final Map<String, Integer> VAL = new HashMap<>();

    static {
        for (int i = 0; i < UNI.size(); i++) {
            VAL.put(Texto.norm(UNI.get(i)), i);
        }
        DEC.forEach((k, w) -> VAL.put(w, k * 10));
        Object[][] extra = {{"un", 1}, {"una", 1}, {"veintiun", 21}, {"cien", 100}, {"ciento", 100},
                {"doscientos", 200}, {"doscientas", 200}, {"trescientos", 300}, {"trescientas", 300},
                {"cuatrocientos", 400}, {"cuatrocientas", 400}, {"quinientos", 500}, {"quinientas", 500},
                {"seiscientos", 600}, {"seiscientas", 600}, {"setecientos", 700}, {"setecientas", 700},
                {"ochocientos", 800}, {"ochocientas", 800}, {"novecientos", 900}, {"novecientas", 900},
                {"primero", 1}, {"segundo", 2}, {"tercero", 3}};
        for (Object[] e : extra) {
            VAL.put((String) e[0], (Integer) e[1]);
        }
    }

    private static final Set<String> COMUNES = Set.of(("sala salas juzgado corte superior suprema juez jueces senor senora "
            + "senores ley leyes codigo procesal civil trabajo nueva constitucion politica estado tribunal constitucional "
            + "decreto supremo legislativo resolucion sentencia auto casacion articulo ministerio publico poder judicial puno "
            + "peru lima director debates relator relatoria abogado apelante recurrido demandante demandado demandada "
            + "secretaria soles declarar fundada infundada improcedente revoque confirme dispone primero segundo tercero cuarto")
            .split(" "));

    private static final Pattern MILES = Pattern.compile("(\\d)[.,\\s](?=\\d{3}(?!\\d))");
    private static final Pattern DIGITOS = Pattern.compile("\\d+");
    private static final Pattern NO_PALABRA = Pattern.compile("[^\\w\\s]");
    private static final Pattern ORACIONES = Pattern.compile("(?<=[.:;?!])\\s+|\\n+");
    private static final Pattern BORDES = Pattern.compile("^[^\\wÁÉÍÓÚÑáéíóúñ]+|[^\\wÁÉÍÓÚÑáéíóúñ]+$");
    private static final Pattern MAYUSCULA = Pattern.compile("^[A-ZÁÉÍÓÚÑ]");

    /**
     * Cifras de la redacción que no están en la fuente ni en el expediente, y palabras con mayúscula
     * (posibles nombres) que no aparecen en ninguno de los dos.
     */
    public List<String> verificar(String redaccion, String fuente, String expediente) {
        String f = Texto.norm(fuente);
        String exp = Texto.norm(expediente);
        Set<String> nf = numerosEn(fuente);
        Set<String> ne = numerosEn(expediente);
        Set<String> out = new LinkedHashSet<>();

        Set<String> cifras = new LinkedHashSet<>();
        Matcher m = DIGITOS.matcher(MILES.matcher(redaccion).replaceAll("$1"));
        while (m.find()) {
            cifras.add(m.group());
        }
        for (String x : cifras) {
            String v = canonico(x);
            if (!nf.contains(v) && !ne.contains(v)) {
                out.add(x);
            }
        }

        Set<String> bolsa = new HashSet<>();
        bolsa.addAll(Arrays.asList(f.split("[^a-z0-9ñ]+")));
        bolsa.addAll(Arrays.asList(exp.split("[^a-z0-9ñ]+")));
        for (String x : (f + " " + exp).split(" ")) {
            bolsa.add(x.replaceAll("\\W", ""));
        }
        for (String o : ORACIONES.split(redaccion)) {
            String[] palabras = o.trim().split("\\s+");
            for (int k = 1; k < palabras.length; k++) {
                String l = BORDES.matcher(palabras[k]).replaceAll("");
                if (l.length() < 4 || !MAYUSCULA.matcher(l).find()) {
                    continue;
                }
                String x = Texto.norm(l).replaceAll("\\W", "");
                if (!COMUNES.contains(x) && !bolsa.contains(x)) {
                    out.add(l);
                }
            }
        }
        return new ArrayList<>(out);
    }

    /** Números del texto, en cifras o en letras («dos mil veinticinco» → 2025). */
    public static Set<String> numerosEn(String s) {
        Set<String> set = new HashSet<>();
        if (s == null) {
            return set;
        }
        Matcher m = DIGITOS.matcher(MILES.matcher(s).replaceAll("$1"));
        while (m.find()) {
            set.add(canonico(m.group()));
        }
        String[] tk = NO_PALABRA.matcher(Texto.norm(s)).replaceAll(" ").split("\\s+");
        long[] tot = {0}, par = {0}, ult = {0};
        boolean[] on = {false};
        Runnable fin = () -> {
            if (on[0]) {
                set.add(String.valueOf(tot[0] + par[0]));
            }
            tot[0] = par[0] = ult[0] = 0;
            on[0] = false;
        };
        for (int k = 0; k < tk.length; k++) {
            String w = tk[k];
            Integer v = VAL.get(w);
            if (v != null) {
                long u = ult[0];
                boolean sigue = (u >= 100 && v < 100) || (u >= 20 && u % 10 == 0 && v < 10 && u < 100) || u == 1000;
                if (on[0] && u != 0 && !sigue) {
                    fin.run();
                }
                par[0] += v;
                on[0] = true;
                ult[0] = v;
            } else if (w.equals("mil")) {
                tot[0] += (par[0] == 0 ? 1 : par[0]) * 1000;
                par[0] = 0;
                on[0] = true;
                ult[0] = 1000;
            } else if (!(w.equals("y") && on[0] && k + 1 < tk.length && VAL.containsKey(tk[k + 1]))) {
                fin.run();
            }
        }
        fin.run();
        return set;
    }

    /** Todo lo que se sabe del expediente y de la vista, para aceptar nombres y cifras que vienen de ahí. */
    public static String datosExpediente(Audiencia a) {
        Expediente e = a.getExpediente();
        Stream<String> exp = e == null ? Stream.empty() : Stream.concat(
                Stream.of(e.getNumero(), e.getMateria(), e.getProceso(), e.getProcedencia(), e.getResolucionApelada()),
                e.getPartes().stream().map(ParteProcesal::getNombre));
        Stream<String> vista = Stream.concat(
                Stream.of(a.getRelator(), a.getSecretario(), a.getSala() == null ? null : a.getSala().getNombre(),
                        a.getSala() == null ? null : a.getSala().getSede(),
                        a.getFechaHora() == null ? null : a.getFechaHora().toLocalDate().toString()),
                Stream.concat(a.getColegiado().stream().map(MiembroColegiado::getNombre),
                        a.getAbogados().stream().flatMap(x -> Stream.of(x.getNombre(), x.getColegiatura(),
                                x.getCasillaElectronica(), x.getCasillaJudicial()))));
        return Stream.concat(exp, vista).filter(Objects::nonNull).collect(Collectors.joining(" "));
    }

    private static String canonico(String digitos) {
        return new BigInteger(digitos).toString();
    }
}
