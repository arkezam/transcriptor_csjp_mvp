package pe.csjp.transcriptor.service.reglas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import pe.csjp.transcriptor.entity.Correccion;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.MotivoCorreccion;
import pe.csjp.transcriptor.util.NombresIntranet;
import pe.csjp.transcriptor.util.Texto;

/**
 * Corrige errores típicos del modelo de transcripción con lo que ya se sabe de la audiencia: los nombres
 * de jueces, relator, secretario, partes y abogados, el número de expediente, la ciudad de la sede y el
 * glosario de Relatoría. Cada palabra cambiada queda marcada con lo que decía antes, para mostrarlo en la
 * revisión y poder deshacerlo.
 *
 * <p>Es conservador a propósito: un nombre se corrige solo si lo transcrito se le parece mucho al oído
 * (comparación fonética del castellano) y empieza con mayúscula; las palabras comunes no se tocan.
 */
public final class CorrectorTranscripcion {

    private CorrectorTranscripcion() {
    }

    // ================================================================== vocabulario

    /** Variante del glosario en palabras normalizadas (sin tildes, mayúsculas ni signos). */
    record Reemplazo(List<String> variante, String correcto) {
    }

    /** Forma correcta que se busca por parecido. propio: nombre de persona u organización. */
    record Candidato(String texto, int palabras, String clave, String fonetica, MotivoCorreccion motivo, boolean propio) {
    }

    /** Lo que el corrector sabe de una audiencia. Se arma una vez y se usa en todas sus intervenciones. */
    public static final class Vocabulario {
        private final List<Reemplazo> reemplazos = new ArrayList<>();
        private final Map<String, Candidato> candidatos = new LinkedHashMap<>();
        private String expediente;
        private boolean sedePuno;
        private String sede;
        private int maxPalabras = 1;
        /** Para el refuerzo de frases del modelo de transcripción: formas correctas, sin variantes. */
        private final Set<String> frases = new LinkedHashSet<>();

        /** Persona: se busca el nombre completo y sus partes (apellidos, nombre y apellido…), en cualquier orden. */
        public Vocabulario persona(String nombre) {
            List<String> w = palabrasDe(formaDeActa(nombre));
            int n = w.size();
            frasesDeNombre(w, true);
            for (int r = 0; r < n; r++) {
                List<String> rot = new ArrayList<>(w.subList(r, n));
                rot.addAll(w.subList(0, r));
                for (int i = 0; i < n; i++) {
                    for (int j = i + 2; j <= n; j++) {
                        List<String> sub = rot.subList(i, j);
                        if (!PARTICULAS.contains(Texto.norm(sub.getFirst())) && !PARTICULAS.contains(Texto.norm(sub.getLast()))) {
                            agregar(String.join(" ", sub), MotivoCorreccion.NOMBRE, true);
                        }
                    }
                }
            }
            for (String s : w) {
                if (!PARTICULAS.contains(Texto.norm(s)) && fonetica(s).length() >= 5) {
                    agregar(s, MotivoCorreccion.NOMBRE, true);
                }
            }
            return this;
        }

        /** Organización: el nombre completo y los tramos de dos o más palabras («Andina Néstor Cáceres»). */
        public Vocabulario organizacion(String nombre) {
            List<String> w = palabrasDe(formaDeActa(nombre));
            int n = w.size();
            frasesDeNombre(w, false);
            for (int i = 0; i < n; i++) {
                for (int j = i + 2; j <= n; j++) {
                    List<String> sub = w.subList(i, j);
                    String texto = String.join(" ", sub);
                    if (!PARTICULAS.contains(Texto.norm(sub.getFirst())) && !PARTICULAS.contains(Texto.norm(sub.getLast()))
                            && fonetica(texto).length() >= 10) {
                        agregar(texto, MotivoCorreccion.NOMBRE, true);
                    }
                }
            }
            return this;
        }

        /** Término del glosario sin variantes: se busca por parecido. */
        public Vocabulario termino(String termino) {
            if (termino != null && !termino.isBlank()) {
                String t = String.join(" ", palabrasDe(termino));
                agregar(t, MotivoCorreccion.GLOSARIO, false);
                frases.add(t);
                // Solo en minúscula, el refuerzo deja «D demandante» al empezar una oración
                if (Character.isLowerCase(t.charAt(0))) {
                    frases.add(Character.toUpperCase(t.charAt(0)) + t.substring(1));
                }
            }
            return this;
        }

        /** Variante exacta del glosario. */
        public Vocabulario reemplazo(String variante, String correcto) {
            if (variante == null || correcto == null || correcto.isBlank()) {
                return this;
            }
            List<String> claves = palabrasDe(variante).stream().map(s -> Tok.claveDe(Tok.nucleoDe(s)))
                    .filter(s -> !s.isEmpty()).toList();
            if (!claves.isEmpty()) {
                reemplazos.add(new Reemplazo(claves, correcto.strip()));
            }
            return this;
        }

        public Vocabulario expediente(String numero) {
            this.expediente = numero == null || numero.isBlank() ? null : numero.strip();
            return this;
        }

        public Vocabulario sede(String sede) {
            this.sede = sede == null || sede.isBlank() ? null : sede.strip();
            // El modelo confunde «Puno» con «uno»/«1»: la regla solo tiene sentido para esa sede
            this.sedePuno = this.sede != null && Texto.norm(this.sede).equals("puno");
            if (this.sede != null) {
                frases.add(this.sede);
            }
            return this;
        }

        /**
         * Frases para reforzar en el modelo de transcripción, en su forma correcta: nombres completos, sus
         * tramos de dos palabras («Coaquira Mollehuanca»), los apellidos y nombres sueltos de las personas,
         * los tramos de hasta tres palabras de las organizaciones, la sede y los términos del glosario.
         * El refuerzo solo ayuda si se dice la frase entera: por eso van también las partes.
         */
        public List<String> frasesRefuerzo() {
            return frases.stream().limit(MAX_FRASES).toList();
        }

        private static boolean tramoValido(List<String> sub) {
            return !PARTICULAS.contains(Texto.norm(sub.getFirst())) && !PARTICULAS.contains(Texto.norm(sub.getLast()));
        }

        private void frasesDeNombre(List<String> w, boolean persona) {
            int n = w.size();
            if (n == 0) {
                return;
            }
            String completo = String.join(" ", w);
            if (completo.length() <= MAX_LARGO_FRASE) {
                frases.add(completo);
            }
            // La intranet pone los apellidos primero y en la audiencia se dice «Néstor Huaraya»: en las
            // personas van también las rotaciones del nombre y sus tramos
            int rotaciones = persona && n <= 5 ? n : 1;
            int hasta = persona ? 2 : 3;
            for (int r = 0; r < rotaciones; r++) {
                List<String> rot = new ArrayList<>(w.subList(r, n));
                rot.addAll(w.subList(0, r));
                if (r > 0 && tramoValido(rot)) {
                    frases.add(String.join(" ", rot));
                }
                for (int largo = 2; largo <= Math.min(hasta, n - 1); largo++) {
                    for (int i = 0; i + largo <= n; i++) {
                        List<String> sub = rot.subList(i, i + largo);
                        if (tramoValido(sub)) {
                            frases.add(String.join(" ", sub));
                        }
                    }
                }
            }
            if (persona) {
                for (String s : w) {
                    String k = Texto.norm(s).replaceAll("[^a-z]", "");
                    if (k.length() >= 4 && !PARTICULAS.contains(k) && !COMUNES.contains(k)) {
                        frases.add(s);
                    }
                }
            }
        }

        /** Un nombre escrito todo en mayúsculas se busca y se escribe como en el acta: «Diego Salinas». */
        private static String formaDeActa(String nombre) {
            if (nombre == null || nombre.chars().noneMatch(Character::isUpperCase) || nombre.chars().anyMatch(Character::isLowerCase)) {
                return nombre;
            }
            return NombresIntranet.parte(nombre, null);
        }

        public boolean vacio() {
            return reemplazos.isEmpty() && candidatos.isEmpty() && expediente == null && sede == null;
        }

        private void agregar(String texto, MotivoCorreccion motivo, boolean propio) {
            if (texto.isBlank() || candidatos.containsKey(texto)) {
                return;
            }
            List<String> w = palabrasDe(texto);
            String clave = w.stream().map(s -> Tok.claveDe(Tok.nucleoDe(s))).collect(Collectors.joining(" "));
            String fon = w.stream().map(s -> fonetica(Tok.nucleoDe(s))).collect(Collectors.joining());
            if (fon.isEmpty()) {
                return;
            }
            candidatos.put(texto, new Candidato(texto, w.size(), clave, fon, motivo, propio));
            maxPalabras = Math.max(maxPalabras, w.size());
        }
    }

    // ================================================================== resultado

    public record Resultado(List<Palabra> palabras, int correcciones) {
    }

    /** Corrige una lista de palabras. Las ya corregidas o protegidas no se vuelven a tocar. */
    public static Resultado corregir(List<Palabra> palabras, Vocabulario v) {
        if (palabras == null || palabras.isEmpty() || v == null || v.vacio()) {
            return new Resultado(palabras, 0);
        }
        int grupo = siguienteGrupo(palabras);
        List<Palabra> actual = palabras;
        int total = 0;
        for (int paso = 0; paso < 4; paso++) {
            List<Tok> toks = actual.stream().map(Tok::de).toList();
            List<Cambio> cambios = switch (paso) {
                case 0 -> reemplazos(toks, v);
                case 1 -> sede(toks, v);
                case 2 -> expediente(toks, v);
                default -> parecidos(toks, v);
            };
            if (!cambios.isEmpty()) {
                List<Palabra> nuevas = new ArrayList<>(toks.size());
                int aplicados = aplicar(toks, cambios, grupo, nuevas);
                if (aplicados > 0) {
                    actual = nuevas;
                    grupo += aplicados;
                    total += aplicados;
                }
            }
        }
        return new Resultado(actual, total);
    }

    /** Texto sin tiempos (redacción de la IA, citas, literal sin palabras): las mismas correcciones, sin marcas. */
    public static String corregirTexto(String texto, Vocabulario v) {
        if (texto == null || texto.isBlank() || v == null || v.vacio()) {
            return texto;
        }
        String[] lineas = texto.split("\n", -1);
        boolean cambio = false;
        for (int k = 0; k < lineas.length; k++) {
            String linea = lineas[k];
            if (linea.isBlank()) {
                continue;
            }
            String[] partes = linea.strip().split("\\s+");
            List<Palabra> ps = new ArrayList<>(partes.length);
            for (String p : partes) {
                ps.add(new Palabra(p, 0, 0, null));
            }
            Resultado r = corregir(ps, v);
            if (r.correcciones() > 0) {
                String ind = linea.substring(0, linea.indexOf(linea.strip()));
                lineas[k] = ind + r.palabras().stream().map(Palabra::texto).collect(Collectors.joining(" "));
                cambio = true;
            }
        }
        return cambio ? String.join("\n", lineas) : texto;
    }

    /**
     * Devuelve las palabras con la corrección {@code grupo} deshecha: vuelve lo que transcribió el modelo,
     * protegido para que el corrector no lo cambie otra vez. null si no hay esa corrección o quedó partida.
     */
    public static List<Palabra> deshacer(List<Palabra> palabras, int grupo) {
        if (palabras == null) {
            return null;
        }
        int desde = -1;
        int hasta = -1;
        for (int k = 0; k < palabras.size(); k++) {
            Correccion c = palabras.get(k).correccion();
            if (c != null && c.grupo() == grupo) {
                if (desde < 0) {
                    desde = k;
                }
                hasta = k;
            }
        }
        if (desde < 0 || palabras.get(desde).correccion().antes() == null) {
            return null;
        }
        List<Palabra> out = new ArrayList<>(palabras.subList(0, desde));
        for (Palabra a : palabras.get(desde).correccion().antes()) {
            out.add(new Palabra(a.texto(), a.inicio(), a.fin(), a.prob(), null, true));
        }
        out.addAll(palabras.subList(hasta + 1, palabras.size()));
        return out;
    }

    static int siguienteGrupo(List<Palabra> palabras) {
        int max = 0;
        for (Palabra p : palabras) {
            if (p.correccion() != null) {
                max = Math.max(max, p.correccion().grupo());
            }
        }
        return max + 1;
    }

    // ================================================================== pasos

    private record Cambio(int desde, int cuantas, List<String> nuevas, MotivoCorreccion motivo, boolean ajustarMayuscula) {
    }

    /** 1. Variantes del glosario, exactas: la más larga primero. */
    private static List<Cambio> reemplazos(List<Tok> toks, Vocabulario v) {
        if (v.reemplazos.isEmpty()) {
            return List.of();
        }
        List<Reemplazo> rs = v.reemplazos.stream()
                .sorted(Comparator.comparingInt((Reemplazo r) -> r.variante().size()).reversed()).toList();
        List<Cambio> out = new ArrayList<>();
        int i = 0;
        while (i < toks.size()) {
            Cambio hallado = null;
            for (Reemplazo r : rs) {
                int n = r.variante().size();
                if (i + n > toks.size()) {
                    continue;
                }
                boolean coincide = true;
                for (int j = 0; j < n && coincide; j++) {
                    Tok t = toks.get(i + j);
                    coincide = t.p().corregible() && t.clave().equals(r.variante().get(j));
                }
                if (coincide) {
                    hallado = new Cambio(i, n, palabrasDe(r.correcto()), MotivoCorreccion.GLOSARIO, true);
                    break;
                }
            }
            if (hallado != null) {
                out.add(hallado);
                i += hallado.cuantas();
            } else {
                i++;
            }
        }
        return out;
    }

    private static final Pattern UNO_Y_DIA = Pattern.compile("1[.,](\\d{1,2})");
    private static final Set<String> MESES = Set.of("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "setiembre", "septiembre", "octubre", "noviembre", "diciembre");
    private static final Set<String> ANTES_DE_NUMERO = Set.of("numero", "nro", "n", "no", "n°", "resolucion");

    /**
     * 2. «Puno» que el modelo escribió como «1» o «uno»: en la fecha de una resolución («1.6 de mayo» →
     * «Puno, 6 de mayo») y en «Distrito Judicial de 1».
     */
    private static List<Cambio> sede(List<Tok> toks, Vocabulario v) {
        if (!v.sedePuno) {
            return List.of();
        }
        List<Cambio> out = new ArrayList<>();
        for (int i = 0; i < toks.size(); i++) {
            Tok t = toks.get(i);
            if (!t.p().corregible()) {
                continue;
            }
            Matcher m = UNO_Y_DIA.matcher(t.nucleo());
            boolean uno = t.clave().equals("1") || t.clave().equals("uno");
            if (m.matches() && esDia(m.group(1)) && esFecha(toks, i + 1)) {
                out.add(new Cambio(i, 1, List.of(v.sede + ",", m.group(1)), MotivoCorreccion.SEDE, false));
            } else if (uno && i + 1 < toks.size() && esDia(toks.get(i + 1).nucleo()) && esFecha(toks, i + 2)
                    && (i == 0 || !ANTES_DE_NUMERO.contains(toks.get(i - 1).clave()))) {
                out.add(new Cambio(i, 1, List.of(t.suf().isEmpty() ? v.sede + "," : v.sede), MotivoCorreccion.SEDE, false));
            } else if (uno && i >= 2 && toks.get(i - 1).clave().equals("de")
                    && Set.of("judicial", "justicia").contains(toks.get(i - 2).clave())) {
                out.add(new Cambio(i, 1, List.of(v.sede), MotivoCorreccion.SEDE, false));
            }
        }
        return out;
    }

    private static boolean esDia(String s) {
        if (!s.matches("\\d{1,2}")) {
            return false;
        }
        int d = Integer.parseInt(s);
        return d >= 1 && d <= 31;
    }

    private static boolean esFecha(List<Tok> toks, int j) {
        return j + 1 < toks.size() && toks.get(j).clave().equals("de") && MESES.contains(toks.get(j + 1).clave());
    }

    private static final Pattern EXP_PARECIDO = Pattern.compile("(\\d{1,5})-(\\d{4})(-[0-9A-Za-z]+){2,}");
    private static final Pattern EXP_OFICIAL = Pattern.compile("(\\d+)-(\\d{4})-.*");

    /** 3. El número de expediente de la audiencia con su formato oficial («JR-LEAL-01» → «JR-LA-01»). */
    private static List<Cambio> expediente(List<Tok> toks, Vocabulario v) {
        if (v.expediente == null) {
            return List.of();
        }
        Matcher oficial = EXP_OFICIAL.matcher(v.expediente);
        if (!oficial.matches()) {
            return List.of();
        }
        int numero = Integer.parseInt(oficial.group(1));
        String anio = oficial.group(2);
        List<Cambio> out = new ArrayList<>();
        for (int i = 0; i < toks.size(); i++) {
            Tok t = toks.get(i);
            Matcher m = EXP_PARECIDO.matcher(t.nucleo());
            if (t.p().corregible() && m.matches() && Integer.parseInt(m.group(1)) == numero && m.group(2).equals(anio)
                    && !t.nucleo().equalsIgnoreCase(v.expediente)) {
                out.add(new Cambio(i, 1, List.of(v.expediente), MotivoCorreccion.EXPEDIENTE, false));
            }
        }
        return out;
    }

    private record Hallazgo(int desde, int cuantas, Candidato c, double similitud, boolean exacto) {
        double puntaje() {
            return similitud * c.fonetica().length();
        }
    }

    /** 4. Nombres de la audiencia y términos del glosario que se parecen a lo transcrito. */
    private static List<Cambio> parecidos(List<Tok> toks, Vocabulario v) {
        if (v.candidatos.isEmpty()) {
            return List.of();
        }
        List<Hallazgo> hallazgos = new ArrayList<>();
        int maxN = v.maxPalabras + 1;
        for (int i = 0; i < toks.size(); i++) {
            StringBuilder fon = new StringBuilder();
            StringBuilder clave = new StringBuilder();
            StringBuilder texto = new StringBuilder();
            for (int n = 1; n <= maxN && i + n <= toks.size(); n++) {
                Tok t = toks.get(i + n - 1);
                if (!t.p().corregible() || t.nucleo().isEmpty() || t.digitos() || (n > 1 && toks.get(i + n - 2).corte())) {
                    break;
                }
                fon.append(t.fon());
                clave.append(n > 1 ? " " : "").append(t.clave());
                texto.append(n > 1 ? " " : "").append(t.nucleo());
                evaluar(toks, i, n, fon.toString(), clave.toString(), texto.toString(), v, hallazgos);
            }
        }
        return elegir(hallazgos, toks.size());
    }

    private static void evaluar(List<Tok> toks, int i, int n, String fon, String clave, String texto, Vocabulario v,
                                List<Hallazgo> out) {
        boolean mayusculas = toks.get(i).mayuscula() && toks.get(i + n - 1).mayuscula();
        boolean conector = false;
        for (int k = i; k < i + n && !conector; k++) {
            conector = CONECTORES.contains(toks.get(k).clave());
        }
        for (Candidato c : v.candidatos.values()) {
            // Un nombre puede venir partido o pegado (una palabra de más o de menos); un término del glosario, no
            boolean mismoLargo = c.palabras() == n;
            if (Math.abs(c.palabras() - n) > 1 || (c.palabras() == 1 && n != 1) || (c.propio() && !mayusculas)
                    || (!mismoLargo && (!c.propio() || conector))) {
                continue;
            }
            if (texto.equalsIgnoreCase(c.texto())) {
                // Igual, o solo con otras mayúsculas («Casilla Electrónica»): se deja como está
                out.add(new Hallazgo(i, n, c, 1, true));
                continue;
            }
            if (clave.equals(c.clave())) {
                // Solo cambian tildes o mayúsculas
                out.add(new Hallazgo(i, n, c, 1, false));
                continue;
            }
            int largo = c.fonetica().length();
            double umbral;
            if (c.palabras() == 1) {
                if (largo < (c.propio() ? 5 : 8) || COMUNES.contains(clave)) {
                    continue;
                }
                umbral = 0.85;
            } else {
                if (largo < 8) {
                    continue;
                }
                umbral = c.propio() ? (largo >= 14 ? 0.75 : 0.80) : 0.85;
            }
            int lw = fon.length();
            if (Math.abs(largo - lw) > (1 - umbral) * Math.max(largo, lw)) {
                continue;
            }
            // «colegiaturas», «demandado»: otra forma de la misma palabra, no un error
            if (!c.propio() && raiz(clave).equals(raiz(c.clave()))) {
                continue;
            }
            double sim = 1 - distancia(fon, c.fonetica()) / Math.max(largo, lw);
            if (sim >= umbral) {
                out.add(new Hallazgo(i, n, c, sim, false));
            }
        }
    }

    /** Sin solaparse: primero lo que cubre más y se parece más; una ventana con dos candidatos parejos se descarta. */
    private static List<Cambio> elegir(List<Hallazgo> hallazgos, int total) {
        Map<Long, List<Hallazgo>> porVentana = new HashMap<>();
        for (Hallazgo h : hallazgos) {
            porVentana.computeIfAbsent(((long) h.desde() << 16) | h.cuantas(), k -> new ArrayList<>()).add(h);
        }
        List<Hallazgo> mejores = new ArrayList<>();
        for (List<Hallazgo> lista : porVentana.values()) {
            lista.sort(Comparator.comparingDouble(Hallazgo::similitud).reversed()
                    .thenComparing(Hallazgo::exacto, Comparator.reverseOrder()));
            Hallazgo mejor = lista.getFirst();
            boolean dudoso = !mejor.exacto() && lista.stream().skip(1)
                    .anyMatch(o -> !o.c().clave().equals(mejor.c().clave()) && mejor.similitud() - o.similitud() < 0.03);
            if (!dudoso) {
                mejores.add(mejor);
            }
        }
        mejores.sort(Comparator.comparingDouble(Hallazgo::puntaje).reversed()
                .thenComparing(Hallazgo::exacto, Comparator.reverseOrder())
                .thenComparingInt(Hallazgo::desde));
        boolean[] ocupada = new boolean[total];
        List<Cambio> out = new ArrayList<>();
        for (Hallazgo h : mejores) {
            boolean libre = true;
            for (int k = h.desde(); k < h.desde() + h.cuantas() && libre; k++) {
                libre = !ocupada[k];
            }
            if (!libre) {
                continue;
            }
            for (int k = h.desde(); k < h.desde() + h.cuantas(); k++) {
                ocupada[k] = true;
            }
            if (!h.exacto()) {
                out.add(new Cambio(h.desde(), h.cuantas(), palabrasDe(h.c().texto()), h.c().motivo(), !h.c().propio()));
            }
        }
        out.sort(Comparator.comparingInt(Cambio::desde));
        return out;
    }

    // ================================================================== aplicar

    private static int aplicar(List<Tok> toks, List<Cambio> cambios, int grupo, List<Palabra> out) {
        int k = 0;
        int g = grupo;
        int aplicados = 0;
        for (Cambio c : cambios) {
            while (k < c.desde()) {
                out.add(toks.get(k++).p());
            }
            List<Tok> orig = toks.subList(c.desde(), c.desde() + c.cuantas());
            List<String> textos = new ArrayList<>(c.nuevas());
            if (c.ajustarMayuscula() && orig.getFirst().mayuscula()) {
                textos.set(0, capitalizar(textos.getFirst()));
            }
            textos.set(0, orig.getFirst().pre() + textos.getFirst());
            textos.set(textos.size() - 1, textos.getLast() + orig.getLast().suf());
            String antes = orig.stream().map(t -> t.p().texto()).collect(Collectors.joining(" "));
            if (antes.equals(String.join(" ", textos))) {
                orig.forEach(t -> out.add(t.p()));
                k += c.cuantas();
                continue;
            }
            List<Palabra> originales = orig.stream().map(Tok::p).toList();
            double ini = originales.getFirst().inicio();
            double fin = originales.getLast().fin();
            int m = textos.size();
            for (int j = 0; j < m; j++) {
                double a = m == originales.size() ? originales.get(j).inicio() : redondear(ini + (fin - ini) * j / m);
                double b = m == originales.size() ? originales.get(j).fin() : redondear(ini + (fin - ini) * (j + 1) / m);
                out.add(new Palabra(textos.get(j), a, b, null,
                        new Correccion(g, c.motivo(), j == 0 ? List.copyOf(originales) : null), null));
            }
            g++;
            aplicados++;
            k += c.cuantas();
        }
        while (k < toks.size()) {
            out.add(toks.get(k++).p());
        }
        return aplicados;
    }

    private static double redondear(double x) {
        return Math.round(x * 1000) / 1000.0;
    }

    private static String capitalizar(String s) {
        if (s.isEmpty()) {
            return s;
        }
        int cp = s.codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(cp))) + s.substring(Character.charCount(cp));
    }

    private static List<String> palabrasDe(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        return List.of(s.strip().split("\\s+"));
    }

    // ================================================================== palabras y fonética

    /** Palabra con sus signos separados: «(Umbiri),» → pre «(», núcleo «Umbiri», suf «),». */
    private record Tok(Palabra p, String pre, String nucleo, String suf, String clave, String fon) {

        static Tok de(Palabra p) {
            String s = p.texto() == null ? "" : p.texto();
            int a = 0;
            int b = s.length();
            while (a < b && !Character.isLetterOrDigit(s.charAt(a))) {
                a++;
            }
            while (b > a && !Character.isLetterOrDigit(s.charAt(b - 1))) {
                b--;
            }
            String nucleo = s.substring(a, b);
            return new Tok(p, s.substring(0, a), nucleo, s.substring(b), claveDe(nucleo), fonetica(nucleo));
        }

        static String nucleoDe(String s) {
            return de(new Palabra(s, 0, 0, null)).nucleo();
        }

        static String claveDe(String nucleo) {
            return Texto.norm(nucleo);
        }

        boolean mayuscula() {
            return !nucleo.isEmpty() && Character.isUpperCase(nucleo.codePointAt(0));
        }

        boolean digitos() {
            return nucleo.chars().anyMatch(Character::isDigit);
        }

        /** Termina una oración: no se une con la palabra siguiente. */
        boolean corte() {
            return suf.chars().anyMatch(ch -> ch == '.' || ch == '?' || ch == '!' || ch == ';' || ch == ':');
        }
    }

    /** Cómo suena en castellano: b/v, s/z/c, ll/y, qu/k, g/j, h muda, hua/gua… */
    static String fonetica(String s) {
        String t = Texto.norm(s).replaceAll("[^a-z0-9]", "");
        t = t.replace("ch", "C")
                .replace("ll", "y")
                .replace("qu", "k")
                .replaceAll("g([ei])", "j$1")
                .replaceAll("gu([ei])", "g$1")
                .replaceAll("gu([ao])", "u$1")
                .replaceAll("c([ei])", "s$1")
                .replace("c", "k")
                .replace("z", "s")
                .replace("x", "ks")
                .replace("v", "b")
                .replace("w", "u")
                .replace("h", "")
                .replaceAll("y($|[^aeiou])", "i$1");
        return t.replaceAll("(.)\\1+", "$1");
    }

    /** Distancia de edición: vocales entre sí y consonantes parecidas cuestan la mitad. */
    static double distancia(String a, String b) {
        int n = a.length();
        int m = b.length();
        double[] prev = new double[m + 1];
        double[] cur = new double[m + 1];
        for (int j = 0; j <= m; j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            for (int j = 1; j <= m; j++) {
                double sub = prev[j - 1] + costo(a.charAt(i - 1), b.charAt(j - 1));
                cur[j] = Math.min(sub, Math.min(prev[j] + 1, cur[j - 1] + 1));
            }
            double[] x = prev;
            prev = cur;
            cur = x;
        }
        return prev[m];
    }

    private static double costo(char x, char y) {
        if (x == y) {
            return 0;
        }
        if (VOCALES.indexOf(x) >= 0 && VOCALES.indexOf(y) >= 0) {
            return 0.5;
        }
        for (String par : PARECIDAS) {
            if (par.indexOf(x) >= 0 && par.indexOf(y) >= 0) {
                return 0.5;
            }
        }
        return 1;
    }

    private static final String VOCALES = "aeiou";
    private static final List<String> PARECIDAS = List.of("bp", "dt", "gk", "rl", "mn", "iy", "jg", "sC");

    /** Sin la terminación de número y género: «colegiaturas» y «colegiatura» tienen la misma raíz. */
    private static String raiz(String clave) {
        return java.util.Arrays.stream(clave.split(" "))
                .map(w -> w.replaceAll("(es|s)$", "").replaceAll("[aeo]$", ""))
                .collect(Collectors.joining(" "));
    }

    /** Tope de frases por audiencia para el refuerzo, y largo máximo de una frase. */
    private static final int MAX_FRASES = 300;
    private static final int MAX_LARGO_FRASE = 120;

    /** «Condori y Quispe» son dos personas: una ventana con estas palabras no se junta en un solo nombre. */
    private static final Set<String> CONECTORES = Set.of("y", "e", "o", "u", "ni", "con", "a");

    /** No separan un tramo de nombre: «Rubín de Celis» sí, pero un tramo no empieza ni termina con ellas. */
    private static final Set<String> PARTICULAS = Set.of("de", "del", "la", "las", "los", "el", "y", "e", "da", "van", "von");

    /** Palabras frecuentes en audiencia que nunca se cambian por un nombre aunque se le parezcan. */
    private static final Set<String> COMUNES = Set.of(
            "senor", "senora", "senores", "senoras", "senorita", "magistrado", "magistrada", "magistrados", "doctor", "doctora",
            "doctores", "gracias", "bien", "buenos", "buenas", "bueno", "buena", "dias", "tardes", "noches", "sala",
            "parte", "partes", "abogado", "abogada", "abogados", "demandante", "demandantes", "demandado", "demandada",
            "demandados", "presidente", "presidenta", "juez", "jueza", "jueces", "superior", "superiores", "relator",
            "relatora", "relatoria", "secretario", "secretaria", "resolucion", "apelacion", "sentencia", "audiencia",
            "causa", "vista", "expediente", "numero", "colegiado", "integrante", "director", "directora", "debates",
            "asimismo", "entonces", "claro", "perfecto", "exactamente", "primero", "segundo", "tercero", "siendo",
            "consecuencia", "universidad", "municipalidad", "gobierno", "regional", "provincial", "distrito",
            "judicial", "corte", "justicia", "ministerio", "trabajo", "empleo", "laboral", "proceso", "codigo",
            "articulo", "procesal", "civil", "recurso", "escrito", "informe", "medios", "probatorios", "pruebas",
            "costas", "costos", "demanda", "adelante", "ninguna", "ninguno", "alguna", "alguno", "todos", "todas",
            "nuevamente", "respecto", "conforme", "derecho", "derechos", "fundada", "infundada", "improcedente",
            "revoca", "confirma", "minutos", "segundos", "palabra", "uso", "sustente", "sustentar", "replica",
            "duplica", "notificacion", "electronica", "casilla", "domicilio", "colegio", "colegiatura", "listo",
            "correcto", "efectivamente", "disculpe", "permiso", "momento", "conexion", "camara", "microfono",
            "escucha", "escuchamos", "procedimiento", "materia", "procedencia", "juzgado", "estado", "nacional",
            "andina", "privada", "publica", "publico", "procurador", "procuradora", "apoderado", "apoderada");
}
