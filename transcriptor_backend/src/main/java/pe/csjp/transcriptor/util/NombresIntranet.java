package pe.csjp.transcriptor.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Arregla los textos que vienen de la intranet (mayúsculas, sin tildes, apellidos primero) para que
 * el acta se lea como las que redacta la Sala: «Diego Salinas Mendoza», «Pampa Quispe Luis»,
 * «Indemnización por despido arbitrario y otros». Las tildes salen de un diccionario corto y de la
 * terminación «-ción»: lo que no conoce lo deja como venía, y Relatoría lo corrige en la ficha.
 */
public final class NombresIntranet {

    private static final Set<String> PARTICULAS = Set.of("de", "del", "la", "las", "los", "y", "e", "vda", "vda.", "viuda");
    private static final Set<String> CONECTORES = Set.of("de", "del", "la", "las", "los", "y", "e", "o", "u", "en", "el",
            "a", "al", "con", "para", "por", "sin", "sobre", "contra");
    private static final Set<String> SIGLAS = Set.of("S.A.", "S.A.C.", "SAC", "S.A.A.", "SAA", "S.R.L.", "SRL", "E.I.R.L.",
            "EIRL", "S.C.R.L.", "SCRL", "R.L.", "EPS", "UNA", "UANCV", "SUNAFIL", "SUNAT", "SUNARP", "SENATI", "ONP", "RENIEC",
            "UGEL", "CTS", "PJ", "CSJ", "MTPE", "SIS", "PNP", "EP", "FAP", "DRE", "DREP", "SERVIR", "ESSALUD", "INDECOPI",
            "OSINERGMIN", "SEDAPAL", "SEDA", "EMSA", "ELPU", "PELT", "ANC", "NLPT", "SAC.", "S.A.C", "S.A");
    /** Palabras que delatan una entidad: las largas valen como prefijo («MUNICIP», «PROCURAD»), las cortas enteras. */
    private static final Pattern ORGANIZACION = Pattern.compile(
            "\\b(?:UNIVERSIDAD|MUNICIP|GOBIERNO|PROYECTO|DIRECCION|GERENCIA|CONTRALORIA|MINISTERIO|EMPRESA|SOCIEDAD"
                    + "|PROCURAD|INSTITUTO|ESSALUD|SUPERINTENDENCIA|SERVICIO|PODER JUDICIAL|TIENDAS|CONSTRUCTORA"
                    + "|CORPORACION|ASOCIACION|COOPERATIVA|RED ASISTENCIAL|HOSPITAL|COLEGIO|SINDICATO|PROGRAMA"
                    + "|AUTORIDAD|ZONA REGISTRAL|CONSORCIO|BENEFICENCIA|AGENCIA|COMPA[NÑ]IA|INDUSTRIA|TRANSPORTES)"
                    + "|\\b(?:BANCO|CAJA|SEGURO|OFICINA|UGEL|ESTUDIO|FONDO|REGION|COMITE|CENTRO|MINERA|GRUPO|ABOGADOS)\\b"
                    + "|(?:^|\\s)(?:S\\.?A\\.?C?\\.?|E\\.?I\\.?R\\.?L\\.?|S\\.?R\\.?L\\.?|S\\.?A\\.?A\\.?|ABOG\\.)(?=\\s|$)");
    /** Nombres de pila frecuentes: si el nombre empieza con uno, ya viene en orden natural. */
    private static final Set<String> NOMBRES_DE_PILA = Set.of("juan", "jose", "luis", "carlos", "jorge", "victor", "cesar",
            "mario", "pedro", "miguel", "angel", "julio", "raul", "edgar", "edwin", "wilber", "wilbert", "walter", "fredy",
            "freddy", "hugo", "oscar", "ricardo", "roberto", "rafael", "ronald", "ruben", "rene", "roger", "diego", "marco",
            "david", "daniel", "alberto", "alfredo", "antonio", "eduardo", "enrique", "ernesto", "fernando", "francisco",
            "german", "guido", "hector", "henry", "ivan", "jaime", "javier", "jesus", "manuel", "martin", "nestor", "pablo",
            "percy", "renzo", "richard", "samuel", "santiago", "sergio", "teofilo", "wilson", "william", "yuri", "alex",
            "alexander", "elvis", "harold", "harol", "edinson", "carlo", "kevin", "americo", "teodoro", "zenon", "simon",
            "maria", "ana", "rosa", "carmen", "elena", "luz", "julia", "juana", "martha", "marta", "gloria", "flor", "nancy",
            "patricia", "sonia", "silvia", "ruth", "lucia", "sofia", "veronica", "monica", "yessica", "jessica", "catalina",
            "angela", "zulema", "heidy", "karen", "fatima", "erika", "erica", "vania", "sara", "tania", "nataly", "yovana",
            "giovanna", "liliana", "lilia", "maribel", "mariluz", "betsabe", "genoveva", "nohelia", "aydee", "yulisa", "mary",
            "xiomara", "xiomari", "ines", "irma", "olga", "norma", "doris", "edith", "elizabeth", "isabel", "milagros", "rocio");
    private static final Map<String, String> TILDES = Map.ofEntries(
            // Nombres y apellidos
            Map.entry("diaz", "díaz"), Map.entry("raul", "raúl"), Map.entry("anibal", "aníbal"), Map.entry("solorzano", "solórzano"),
            Map.entry("rodriguez", "rodríguez"), Map.entry("gonzalez", "gonzález"), Map.entry("martinez", "martínez"),
            Map.entry("hernandez", "hernández"), Map.entry("fernandez", "fernández"), Map.entry("lopez", "lópez"),
            Map.entry("perez", "pérez"), Map.entry("gomez", "gómez"), Map.entry("sanchez", "sánchez"), Map.entry("ramirez", "ramírez"),
            Map.entry("jimenez", "jiménez"), Map.entry("gutierrez", "gutiérrez"), Map.entry("alvarez", "álvarez"),
            Map.entry("vasquez", "vásquez"), Map.entry("velasquez", "velásquez"), Map.entry("velazquez", "velázquez"),
            Map.entry("mendez", "méndez"), Map.entry("benitez", "benítez"), Map.entry("chavez", "chávez"),
            Map.entry("dominguez", "domínguez"), Map.entry("marquez", "márquez"), Map.entry("suarez", "suárez"),
            Map.entry("juarez", "juárez"), Map.entry("galvez", "gálvez"), Map.entry("vilchez", "vílchez"),
            Map.entry("cardenas", "cárdenas"), Map.entry("caceres", "cáceres"), Map.entry("garcia", "garcía"),
            Map.entry("leon", "león"), Map.entry("huaman", "huamán"), Map.entry("rubin", "rubín"), Map.entry("ibanez", "ibáñez"),
            Map.entry("nunez", "núñez"), Map.entry("munoz", "muñoz"), Map.entry("pena", "peña"),
            Map.entry("jose", "josé"), Map.entry("maria", "maría"), Map.entry("jesus", "jesús"), Map.entry("angel", "ángel"),
            Map.entry("angela", "ángela"), Map.entry("angeles", "ángeles"), Map.entry("victor", "víctor"), Map.entry("hector", "héctor"),
            Map.entry("cesar", "césar"), Map.entry("oscar", "óscar"), Map.entry("andres", "andrés"), Map.entry("tomas", "tomás"),
            Map.entry("nicolas", "nicolás"), Map.entry("ines", "inés"), Map.entry("veronica", "verónica"), Map.entry("monica", "mónica"),
            Map.entry("sofia", "sofía"), Map.entry("lucia", "lucía"), Map.entry("benjamin", "benjamín"), Map.entry("joaquin", "joaquín"),
            Map.entry("german", "germán"), Map.entry("ruben", "rubén"), Map.entry("efrain", "efraín"), Map.entry("ramon", "ramón"), Map.entry("roman", "román"),
            Map.entry("simon", "simón"), Map.entry("julian", "julián"), Map.entry("martin", "martín"), Map.entry("adrian", "adrián"),
            Map.entry("ivan", "iván"), Map.entry("dario", "darío"), Map.entry("elias", "elías"), Map.entry("rocio", "rocío"),
            Map.entry("fabian", "fabián"), Map.entry("sebastian", "sebastián"), Map.entry("valentin", "valentín"),
            Map.entry("agustin", "agustín"), Map.entry("teofilo", "teófilo"), Map.entry("hipolito", "hipólito"),
            Map.entry("nestor", "néstor"), Map.entry("maximo", "máximo"), Map.entry("felix", "félix"), Map.entry("saul", "saúl"),
            Map.entry("americo", "américo"), Map.entry("zenon", "zenón"), Map.entry("belen", "belén"), Map.entry("ruth", "ruth"),
            Map.entry("fatima", "fátima"), Map.entry("aydee", "aydeé"), Map.entry("betsabe", "betsabé"), Map.entry("noe", "noé"),
            // Palabras de materias y juzgados
            Map.entry("economicos", "económicos"), Map.entry("economico", "económico"), Map.entry("economica", "económica"),
            Map.entry("economicas", "económicas"), Map.entry("juridico", "jurídico"), Map.entry("juridica", "jurídica"),
            Map.entry("publico", "público"), Map.entry("publica", "pública"), Map.entry("publicos", "públicos"),
            Map.entry("tecnico", "técnico"), Map.entry("medico", "médico"), Map.entry("academico", "académico"),
            Map.entry("unico", "único"), Map.entry("basico", "básico"), Map.entry("minimo", "mínimo"), Map.entry("ultimo", "último"),
            Map.entry("articulo", "artículo"), Map.entry("numero", "número"), Map.entry("region", "región"),
            Map.entry("regimen", "régimen"), Map.entry("credito", "crédito"), Map.entry("tramite", "trámite"),
            Map.entry("via", "vía"), Map.entry("segun", "según"), Map.entry("interes", "interés"), Map.entry("intereses", "intereses"),
            Map.entry("daños", "daños"), Map.entry("perdida", "pérdida"), Map.entry("deposito", "depósito"),
            Map.entry("titulo", "título"), Map.entry("cancelacion", "cancelación"), Map.entry("periodo", "periodo"),
            Map.entry("altiplano", "altiplano"), Map.entry("andina", "andina"), Map.entry("binacional", "binacional"));
    private static final Map<String, String> ORDINALES = Map.of("1", "Primer", "2", "Segundo", "3", "Tercer", "4", "Cuarto",
            "5", "Quinto", "6", "Sexto", "7", "Séptimo", "8", "Octavo", "9", "Noveno");
    private static final Pattern PALABRA = Pattern.compile("\\p{L}+");
    /** Nombres que el SIJ guarda partidos. */
    private static final Map<String, String> CORRECCIONES = Map.of("VELASQ UEZ", "VELASQUEZ");

    private NombresIntranet() {
    }

    /**
     * Persona en orden natural: «CASTILLO SOLORZANO RAUL ANIBAL» → «Raúl Aníbal Castillo Solórzano».
     * Si algún candidato (nombres en orden natural de otra planilla) tiene las mismas palabras, se
     * usa ese orden. Un nombre que ya viene con minúsculas se respeta.
     */
    public static String persona(String impreso, Collection<String> candidatos) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        String limpio = limpiar(impreso);
        if (esOrganizacion(limpio, null)) {
            return organizacion(limpio);
        }
        if (!esMayusculas(limpio)) {
            // Ya viene en orden natural; solo se separan palabras pegadas («CallanPerez»)
            return conTildes(titulo(limpio.replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", " ")));
        }
        String clave = clave(limpio), letras = letras(limpio);
        for (String c : candidatos == null ? List.<String>of() : candidatos) {
            // Por letras también: el PDF a veces pega dos palabras («VIVARSEDANO»)
            if (c != null && (clave(c).equals(clave) || letras(c).equals(letras))) {
                return conTildes(titulo(limpiar(c)));
            }
        }
        return conTildes(titulo(ordenNatural(limpio)));
    }

    /** Parte procesal: las personas conservan «Apellidos Nombres»; las entidades van con mayúscula inicial. */
    public static String parte(String impreso, String documento) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        String limpio = limpiar(impreso);
        if (!esMayusculas(limpio)) {
            return limpio;
        }
        return esOrganizacion(limpio, documento) ? organizacion(limpio) : conTildes(titulo(limpio));
    }

    /** «PAGO DE BENEFICIOS SOCIALES Y/O INDEMNIZACION…» → «Pago de beneficios sociales y/o indemnización…». */
    public static String oracion(String impreso) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        String limpio = limpiar(impreso);
        if (!esMayusculas(limpio)) {
            return limpio;
        }
        String t = conTildes(limpio.toLowerCase(Locale.ROOT));
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    /** «2° JUZGADO DE TRABAJO - ZONA NORTE - SEDE JULIACA» → «Segundo Juzgado de Trabajo - Zona Norte - Sede Juliaca». */
    public static String procedencia(String impreso) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        String limpio = limpiar(impreso).replaceAll("\\s*-\\s*", " - ");
        if (!esMayusculas(limpio)) {
            return limpio;
        }
        Matcher m = Pattern.compile("^(\\d)\\s*[°º]\\s*").matcher(limpio);
        String ordinal = "";
        if (m.find() && ORDINALES.containsKey(m.group(1))) {
            ordinal = ORDINALES.get(m.group(1)) + " ";
            limpio = limpio.substring(m.end());
        }
        return ordinal + organizacion(limpio);
    }

    /** «ORDINARIO» → «Ordinario laboral (Nueva Ley Procesal del Trabajo)»: así lo escriben las actas y se reconoce la NLPT. */
    public static String proceso(String impreso) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        String n = sinTildes(impreso).toUpperCase(Locale.ROOT).strip();
        return switch (n) {
            case "ORDINARIO", "ORDINARIO LABORAL" -> "Ordinario laboral (Nueva Ley Procesal del Trabajo)";
            case "ABREVIADO", "ABREVIADO LABORAL" -> "Abreviado laboral (Nueva Ley Procesal del Trabajo)";
            case "IMPUGNACION DE LAUDO ARBITRAL ECONOMICO" -> "Impugnación de laudo arbitral económico";
            default -> oracion(impreso);
        };
    }

    /** «RESOLUCION 16: 23/01/2023» → «Resolución 16 del 23/01/2023». */
    public static String resolucion(String impreso) {
        if (impreso == null || impreso.isBlank()) {
            return null;
        }
        Matcher m = Pattern.compile("(?i)^RESOLUCI[OÓ]N\\s*(?:N[°º.]*\\s*)?(\\w+)\\s*[:\\-]?\\s*(\\d{1,2}/\\d{1,2}/\\d{2,4})?").matcher(limpiar(impreso));
        if (m.find()) {
            return "Resolución " + m.group(1) + (m.group(2) != null ? " del " + m.group(2) : "");
        }
        return oracion(impreso);
    }

    public static boolean esOrganizacion(String nombre, String documento) {
        if (documento != null && documento.strip().matches("20\\d{9}")) {
            return true;
        }
        return nombre != null && ORGANIZACION.matcher(sinTildes(nombre).toUpperCase(Locale.ROOT)).find();
    }

    /** Las mismas palabras en cualquier orden, sin tildes ni mayúsculas: para comparar nombres. */
    public static String clave(String nombre) {
        return Arrays.stream(sinTildes(nombre).toLowerCase(Locale.ROOT).split("[^\\p{L}]+"))
                .filter(s -> !s.isEmpty()).sorted().collect(Collectors.joining(" "));
    }

    /** Las letras del nombre, ordenadas: reconoce el mismo nombre aunque el PDF haya pegado o partido palabras. */
    public static String letras(String nombre) {
        if (nombre == null) {
            return "";
        }
        char[] c = sinTildes(nombre).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "").toCharArray();
        Arrays.sort(c);
        return new String(c);
    }

    // ---------- internos

    /** «APELLIDO1 APELLIDO2 NOMBRES» → «NOMBRES APELLIDO1 APELLIDO2», con «DE», «DEL», «DE LA» pegados al apellido. */
    static String ordenNatural(String t) {
        List<String> p = new ArrayList<>(Arrays.asList(t.split("\\s+")));
        if (p.size() < 2 || (NOMBRES_DE_PILA.contains(sinTildes(p.getFirst()).toLowerCase(Locale.ROOT))
                && !NOMBRES_DE_PILA.contains(sinTildes(p.getLast()).toLowerCase(Locale.ROOT)))) {
            return t;
        }
        int i = apellido(p, 0);
        int j = i < p.size() ? apellido(p, i) : i;
        if (j >= p.size()) {
            // Sin nombres después de dos apellidos: era un solo apellido
            j = i;
        }
        if (j >= p.size()) {
            return t;
        }
        return String.join(" ", p.subList(j, p.size())) + " " + String.join(" ", p.subList(0, j));
    }

    /** Fin de un apellido que empieza en i: la palabra y, si siguen partículas, las partículas y la palabra siguiente. */
    private static int apellido(List<String> p, int i) {
        int k = i;
        while (k < p.size() && PARTICULAS.contains(p.get(k).toLowerCase(Locale.ROOT))) {
            k++;
        }
        k++;
        while (k < p.size() - 1 && PARTICULAS.contains(p.get(k).toLowerCase(Locale.ROOT))) {
            while (k < p.size() - 1 && PARTICULAS.contains(p.get(k).toLowerCase(Locale.ROOT))) {
                k++;
            }
            k++;
        }
        return Math.min(k, p.size());
    }

    /** Mayúscula inicial en cada palabra, partículas en minúscula salvo al inicio. */
    static String titulo(String t) {
        String[] p = t.toLowerCase(Locale.ROOT).split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < p.length; i++) {
            if (i > 0) {
                b.append(' ');
            }
            b.append(i > 0 && PARTICULAS.contains(p[i]) ? p[i] : capital(p[i]));
        }
        return b.toString();
    }

    /** Entidades: mayúscula inicial, conectores en minúscula y siglas como vienen. */
    static String organizacion(String t) {
        String[] p = t.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < p.length; i++) {
            if (i > 0) {
                b.append(' ');
            }
            String w = p[i];
            String min = w.toLowerCase(Locale.ROOT);
            if (SIGLAS.contains(w.toUpperCase(Locale.ROOT)) || (w.contains(".") && w.length() <= 8 && w.replace(".", "").length() <= 4)) {
                b.append(w.toUpperCase(Locale.ROOT));
            } else if (i > 0 && CONECTORES.contains(min)) {
                b.append(min);
            } else {
                b.append(capital(min));
            }
        }
        return conTildes(b.toString());
    }

    /** Mayúscula al inicio y después de guion o apóstrofo («O’Higgins», «Pérez-Albela»). */
    private static String capital(String w) {
        StringBuilder b = new StringBuilder(w.length());
        boolean sube = true;
        for (char c : w.toCharArray()) {
            b.append(sube ? Character.toUpperCase(c) : c);
            sube = c == '-' || c == '\'' || c == '’' || c == '(' || c == '/';
        }
        return b.toString();
    }

    /** Pone la tilde a las palabras del diccionario y a las terminadas en «-cion» / «-sion». */
    static String conTildes(String t) {
        Matcher m = PALABRA.matcher(t);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String w = m.group();
            String min = w.toLowerCase(Locale.ROOT);
            String con = TILDES.get(min);
            if (con == null && min.length() > 5 && (min.endsWith("cion") || min.endsWith("sion"))) {
                con = min.substring(0, min.length() - 2) + "ón";
            }
            m.appendReplacement(b, Matcher.quoteReplacement(con == null ? w : mismaCaja(w, con)));
        }
        m.appendTail(b);
        return b.toString();
    }

    /** Copia mayúsculas y minúsculas de la palabra original a la palabra con tilde. */
    private static String mismaCaja(String original, String con) {
        if (original.equals(original.toUpperCase(Locale.ROOT)) && original.length() > 1) {
            return con.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(original.charAt(0))) {
            return Character.toUpperCase(con.charAt(0)) + con.substring(1);
        }
        return con;
    }

    private static String limpiar(String t) {
        String l = t.replace('\u00A0', ' ').replaceAll("\\s+", " ").replaceAll("\\s*,\\s*$", "").strip();
        for (Map.Entry<String, String> c : CORRECCIONES.entrySet()) {
            l = l.replace(c.getKey(), c.getValue());
        }
        return l;
    }

    private static boolean esMayusculas(String t) {
        return t.equals(t.toUpperCase(Locale.ROOT));
    }

    private static String sinTildes(String t) {
        return Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
