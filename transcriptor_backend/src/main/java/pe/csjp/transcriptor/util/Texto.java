package pe.csjp.transcriptor.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Utilidades de texto para las reglas: comparar sin tildes ni mayúsculas. */
public final class Texto {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    private static final Pattern PALABRA = Pattern.compile("\\S+");

    private Texto() {
    }

    /** Sin tildes, en minúsculas y con espacios simples. La ñ queda como n. */
    public static String norm(String s) {
        if (s == null) {
            return "";
        }
        String sinMarcas = MARCAS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return ESPACIOS.matcher(sinMarcas.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }

    public static int contarPalabras(String s) {
        if (s == null) {
            return 0;
        }
        Matcher m = PALABRA.matcher(s);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    /** Veces que aparece el patrón. */
    public static int contar(String texto, Pattern patron) {
        Matcher m = patron.matcher(texto);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    public static boolean tiene(String texto, Pattern patron) {
        return patron.matcher(texto).find();
    }

    /** Las dos últimas palabras de un nombre completo. */
    public static String apellidos(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "";
        }
        String[] p = nombre.trim().split("\\s+");
        return p.length <= 2 ? String.join(" ", p) : p[p.length - 2] + " " + p[p.length - 1];
    }

    /** Minuto y segundo para mostrar: 07:45 o 1:02:10. */
    public static String tiempo(double segundos) {
        long s = (long) Math.floor(Math.max(0, segundos));
        long h = s / 3600;
        return h > 0 ? String.format("%d:%02d:%02d", h, s % 3600 / 60, s % 60) : String.format("%02d:%02d", s / 60, s % 60);
    }
}
