package pe.csjp.transcriptor.util;

import java.time.LocalDate;
import java.time.LocalTime;

/** Fecha y hora en letras, como van en el acta. Portado del prototipo SIRA. */
public final class EnLetras {

    private static final String[] UNIDADES = {"cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho",
            "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho",
            "diecinueve", "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis",
            "veintisiete", "veintiocho", "veintinueve"};
    private static final String[] DECENAS = {"", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta",
            "ochenta", "noventa"};
    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre"};
    private static final String[] DIAS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};

    private EnLetras() {
    }

    /** 0 a 99. */
    public static String numero(int n) {
        if (n < 0 || n > 99) {
            throw new IllegalArgumentException("Fuera de rango: " + n);
        }
        return n < 30 ? UNIDADES[n] : DECENAS[n / 10] + (n % 10 == 0 ? "" : " y " + UNIDADES[n % 10]);
    }

    /** «lunes quince de diciembre del año dos mil veinticinco». Solo años 2000 a 2099. */
    public static String fecha(LocalDate f) {
        int anio = f.getYear();
        if (anio < 2000 || anio > 2099) {
            throw new IllegalArgumentException("Año fuera de rango: " + anio);
        }
        int dia = f.getDayOfMonth();
        return DIAS[f.getDayOfWeek().getValue() - 1] + " " + (dia == 1 ? "primero" : numero(dia)) + " de "
                + MESES[f.getMonthValue() - 1] + " del año dos mil" + (anio % 100 == 0 ? "" : " " + numero(anio % 100));
    }

    /** «nueve horas con treinta minutos de la mañana», «una hora de la tarde». */
    public static String hora(LocalTime h) {
        int hh = h.getHour();
        int mm = h.getMinute();
        String tramo = hh < 12 ? "de la mañana" : hh < 19 ? "de la tarde" : "de la noche";
        int h12 = hh % 12 == 0 ? 12 : hh % 12;
        String horas = h12 == 1 ? "una hora" : numero(h12) + " horas";
        String minutos = mm == 0 ? "" : " con " + (mm == 1 ? "un minuto" : apocope(numero(mm)) + " minutos");
        return horas + minutos + " " + tramo;
    }

    /** Como {@link #hora} pero con el artículo: «las nueve horas…», «la una hora…». */
    public static String horaConArticulo(LocalTime h) {
        return articulo(h) + hora(h);
    }

    /** Hora de cierre, como en las actas: «las ocho con treinta y cinco minutos de la mañana», «las nueve de la mañana». */
    public static String horaCierre(LocalTime h) {
        int mm = h.getMinute();
        return articulo(h) + numeroHora(h) + (mm == 0 ? "" : " con " + minutos(mm)) + " " + tramo(h);
    }

    /** Hora de la notificación por estrado: «las cuatro de la tarde», «las cuatro de la tarde con quince minutos». */
    public static String horaEstrado(LocalTime h) {
        int mm = h.getMinute();
        return articulo(h) + numeroHora(h) + " " + tramo(h) + (mm == 0 ? "" : " con " + minutos(mm));
    }

    /** Día de la notificación por estrado: «miércoles 25 de noviembre del año dos mil veintiséis». */
    public static String fechaEstrado(LocalDate f) {
        int anio = f.getYear();
        if (anio < 2000 || anio > 2099) {
            throw new IllegalArgumentException("Año fuera de rango: " + anio);
        }
        return DIAS[f.getDayOfWeek().getValue() - 1] + " " + f.getDayOfMonth() + " de " + MESES[f.getMonthValue() - 1]
                + " del año dos mil" + (anio % 100 == 0 ? "" : " " + numero(anio % 100));
    }

    private static String articulo(LocalTime h) {
        return h.getHour() % 12 == 1 ? "la " : "las ";
    }

    private static String numeroHora(LocalTime h) {
        int h12 = h.getHour() % 12 == 0 ? 12 : h.getHour() % 12;
        return h12 == 1 ? "una" : numero(h12);
    }

    private static String tramo(LocalTime h) {
        int hh = h.getHour();
        return hh < 12 ? "de la mañana" : hh < 19 ? "de la tarde" : "de la noche";
    }

    private static String minutos(int mm) {
        return mm == 1 ? "un minuto" : apocope(numero(mm)) + " minutos";
    }

    /** «veintiuno minutos» → «veintiún minutos»; «treinta y uno» → «treinta y un». */
    private static String apocope(String s) {
        if (s.endsWith("veintiuno")) {
            return s.substring(0, s.length() - "veintiuno".length()) + "veintiún";
        }
        return s.endsWith("uno") ? s.substring(0, s.length() - 1) : s;
    }
}
