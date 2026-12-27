package pe.csjp.transcriptor.integration.intranet;

import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.integration.intranet.CeldasPdf.Celda;
import pe.csjp.transcriptor.integration.intranet.CeldasPdf.Libre;
import pe.csjp.transcriptor.integration.intranet.CeldasPdf.Pagina;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Abogado;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Causa;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Parte;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.TipoPlanilla;

import java.io.IOException;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee los cuatro PDF que la intranet emite para cada día de vistas (programación de 25 columnas,
 * agenda, cuadro de vistas y relación de audiencias). Reconoce cuál es por su título.
 */
public final class LectorPlanillas {

    private static final Map<String, Integer> MESES = Map.ofEntries(
            Map.entry("ENERO", 1), Map.entry("FEBRERO", 2), Map.entry("MARZO", 3), Map.entry("ABRIL", 4),
            Map.entry("MAYO", 5), Map.entry("JUNIO", 6), Map.entry("JULIO", 7), Map.entry("AGOSTO", 8),
            Map.entry("SETIEMBRE", 9), Map.entry("SEPTIEMBRE", 9), Map.entry("OCTUBRE", 10),
            Map.entry("NOVIEMBRE", 11), Map.entry("DICIEMBRE", 12),
            Map.entry("ENE", 1), Map.entry("FEB", 2), Map.entry("MAR", 3), Map.entry("ABR", 4), Map.entry("MAY", 5),
            Map.entry("JUN", 6), Map.entry("JUL", 7), Map.entry("AGO", 8), Map.entry("SET", 9), Map.entry("SEP", 9),
            Map.entry("OCT", 10), Map.entry("NOV", 11), Map.entry("DIC", 12));

    private static final Pattern FECHA = Pattern.compile(
            "(\\d{1,2})\\s+DE\\s+(ENERO|FEBRERO|MARZO|ABRIL|MAYO|JUNIO|JULIO|AGOSTO|SETIEMBRE|SEPTIEMBRE|OCTUBRE|NOVIEMBRE|DICIEMBRE)\\s+DEL?\\s+(\\d{4})");
    private static final Pattern HORA = Pattern.compile("(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(?:([AP])\\.?\\s*M\\.?)?");
    private static final Pattern NUMERO = Pattern.compile("\\d{1,3}");
    private static final Pattern ROL = Pattern.compile(
            "(ABOGAD[OA]S?|PROCURADOR(?:A|ES|AS)?(?: PUBLICOS?)?|APODERAD[OA]S?|REPRESENTANTES?(?: LEGAL(?:ES)?)?)");
    private static final Pattern VACIO = Pattern.compile("[-–—_.\\s]*");
    private static final Pattern PRESIDIDA = Pattern.compile(
            "PRESIDIDA POR (.+?) E INTEGRADA POR (.+?) Y (.+?),\\s*COMUNICA");
    private static final Pattern CONFORMACION = Pattern.compile("([^,(]+?)\\s*\\(([^)]*)\\)");
    private static final float TOL = 1.5f;

    private LectorPlanillas() {
    }

    /** null si el PDF no es una de las planillas conocidas. */
    public static PlanillaLeida leer(byte[] pdf) throws IOException {
        List<Pagina> paginas = CeldasPdf.leer(pdf);
        if (paginas.isEmpty()) {
            return null;
        }
        String cabecera = norm(String.join("\n", textosLibres(paginas.getFirst())) + "\n"
                + String.join("\n", paginas.getFirst().celdas().stream().filter(Celda::negrita).map(Celda::texto).toList()));
        if (cabecera.contains("PROGRAMACION DE VISTAS DE LA CAUSA")) {
            return programacion(paginas);
        }
        if (cabecera.contains("CUADRO DE VISTAS DE LA CAUSA")) {
            return cuadro(paginas);
        }
        if (cabecera.contains("RELACION DE EXPEDIENTES CON AUDIENCIAS")) {
            return relacion(paginas);
        }
        if (Pattern.compile("(?m)^AGENDA\\b").matcher(cabecera).find()) {
            return agenda(paginas);
        }
        return null;
    }

    // ---------- programación de vistas (25 columnas)

    private static PlanillaLeida programacion(List<Pagina> paginas) {
        LocalDate fecha = fechaEn(textosLibres(paginas.getFirst()));
        List<Causa> causas = new ArrayList<>();
        for (Pagina p : paginas) {
            // Las columnas salen de la fila de números 1…25 bajo los títulos
            List<Celda> numeros = p.celdas().stream().filter(c -> c.negrita() && NUMERO.matcher(c.texto()).matches()).toList();
            Celda veinticinco = numeros.stream().filter(c -> c.texto().equals("25")).findFirst().orElse(null);
            Celda orden = p.celdas().stream().filter(c -> norm(c.texto()).replace(" ", "").startsWith("N°ORDEN")
                    || norm(c.texto()).replace(" ", "").startsWith("NORDEN")).findFirst().orElse(null);
            if (veinticinco == null || orden == null) {
                continue;
            }
            List<Celda> columnas = new ArrayList<>(numeros.stream()
                    .filter(c -> Math.abs(c.y1() - veinticinco.y1()) < TOL).sorted(Comparator.comparingDouble(Celda::x1)).toList());
            if (columnas.size() != 25) {
                continue;
            }
            for (Fila f : filas(p, orden, veinticinco.y2())) {
                causas.add(causaProgramacion(f, columnas, fecha));
            }
        }
        return new PlanillaLeida(TipoPlanilla.PROGRAMACION, sala(paginas), fecha == null ? List.of() : List.of(fecha),
                List.of(), null, causas);
    }

    private static Causa causaProgramacion(Fila f, List<Celda> col, LocalDate fechaCabecera) {
        LocalDate fecha = fechaCabecera;
        Integer mes = MESES.get(norm(f.texto(col.get(0))));
        String dia = f.texto(col.get(1));
        if (mes != null && dia.matches("\\d{1,2}")) {
            int anio = fechaCabecera != null ? fechaCabecera.getYear() : LocalDate.now().getYear();
            try {
                fecha = LocalDate.of(anio, mes, Integer.parseInt(dia));
            } catch (DateTimeException e) {
                // Se queda la fecha de la cabecera
            }
        }
        List<Abogado> abogados = new ArrayList<>();
        StringBuilder otros = new StringBuilder();
        abogadoProgramacion(f, col, 13, LadoProcesal.DEMANDANTE, abogados, otros);
        abogadoProgramacion(f, col, 20, LadoProcesal.DEMANDADO, abogados, otros);
        String domDte = nulo(f.texto(col.get(17)));
        String domDdo = nulo(f.texto(col.get(24)));
        return new Causa(fecha, f.orden, hora(f.texto(col.get(2))), expediente(f.lineas(col.get(3))),
                nulo(f.texto(col.get(4))), nulo(f.texto(col.get(5))), nulo(f.texto(col.get(6))), nulo(f.texto(col.get(7))),
                partir(f.texto(col.get(8)), "\\*"), nulo(f.texto(col.get(9))), nulo(f.texto(col.get(10))),
                partes(f.texto(col.get(11)), f.texto(col.get(12)), domDte),
                partes(f.texto(col.get(18)), f.texto(col.get(19)), domDdo),
                abogados, false, nulo(otros.toString()), null, null, null);
    }

    /**
     * La celda del abogado trae primero al del catálogo (en mayúsculas) y luego, pegados, los demás
     * (en mayúsculas y minúsculas): solo el primero se puede separar con seguridad.
     */
    private static void abogadoProgramacion(Fila f, List<Celda> col, int i, LadoProcesal lado,
                                            List<Abogado> abogados, StringBuilder otros) {
        List<String> lineas = f.lineas(col.get(i));
        List<String> principal = new ArrayList<>();
        int k = 0;
        while (k < lineas.size() && esMayusculas(lineas.get(k))) {
            principal.add(lineas.get(k++));
        }
        String nombre = nulo(String.join(" ", principal));
        if (nombre != null) {
            abogados.add(new Abogado(lado, TipoRepresentante.ABOGADO, nombre, nulo(f.texto(col.get(i + 1))),
                    primero(f.texto(col.get(i + 2))), primero(f.texto(col.get(i + 3)))));
        }
        if (k < lineas.size()) {
            if (!otros.isEmpty()) {
                otros.append(" · ");
            }
            otros.append(String.join(" ", lineas.subList(k, lineas.size())));
        }
    }

    // ---------- agenda

    private static PlanillaLeida agenda(List<Pagina> paginas) {
        LocalDate fecha = fechaEn(textosLibres(paginas.getFirst()));
        List<Causa> causas = new ArrayList<>();
        for (Pagina p : paginas) {
            List<Celda> titulos = filaDeTitulos(p, t -> t.equals("DEMANDANTE"));
            if (titulos.size() < 9) {
                continue;
            }
            for (Fila f : filas(p, titulos.getFirst(), titulos.getFirst().y2())) {
                List<Abogado> abogados = new ArrayList<>();
                Boolean apelaDte = abogadosAgenda(f.lineas(titulos.get(4)), f.lineas(titulos.get(5)), LadoProcesal.DEMANDANTE, abogados);
                Boolean apelaDdo = abogadosAgenda(f.lineas(titulos.get(7)), f.lineas(titulos.get(8)), LadoProcesal.DEMANDADO, abogados);
                causas.add(new Causa(fecha, f.orden, hora(f.texto(titulos.get(1))), expediente(f.lineas(titulos.get(2))),
                        null, null, null, null, List.of(), null, null,
                        partes(f.texto(titulos.get(3)), null, null), partes(f.texto(titulos.get(6)), null, null),
                        abogados, true, null, apelaDte, apelaDdo, null));
            }
        }
        return new PlanillaLeida(TipoPlanilla.AGENDA, sala(paginas), fecha == null ? List.of() : List.of(fecha),
                List.of(), null, causas);
    }

    /**
     * «APELANTE» (o «---»), luego cada abogado con su cargo debajo. Si son varios, cada nombre empieza
     * con «-» y un cargo en plural («ABOGADOS») vale para todos los nombres anteriores sin cargo.
     * Las casillas impresas son las del primero.
     *
     * @return si esa parte apela; null si la celda no lo dice
     */
    static Boolean abogadosAgenda(List<String> lineas, List<String> casillas, LadoProcesal lado, List<Abogado> salida) {
        List<String> l = new ArrayList<>(lineas);
        Boolean apela = null;
        if (!l.isEmpty() && norm(l.getFirst()).equals("APELANTE")) {
            apela = true;
            l.removeFirst();
        } else if (!l.isEmpty() && l.getFirst().strip().matches("-{2,}")) {
            apela = false;
            l.removeFirst();
        }
        List<String> sinCargo = new ArrayList<>();
        List<String[]> nombres = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String linea : l) {
            String t = linea.strip();
            if (ROL.matcher(norm(t)).matches()) {
                cerrar(actual, sinCargo);
                for (String n : sinCargo) {
                    nombres.add(new String[]{n, norm(t)});
                }
                sinCargo.clear();
            } else if (t.startsWith("-")) {
                cerrar(actual, sinCargo);
                actual.append(t.substring(1).strip());
            } else if (!t.isEmpty()) {
                if (!actual.isEmpty()) {
                    actual.append(' ');
                }
                actual.append(t);
            }
        }
        cerrar(actual, sinCargo);
        for (String n : sinCargo) {
            nombres.add(new String[]{n, "ABOGADO"});
        }
        String casillaE = null, casillaJ = null;
        String c = String.join(" ", casillas);
        Matcher m = Pattern.compile("(?i)electr[oó]nica\\s*:\\s*([\\w-]+)").matcher(c);
        if (m.find()) {
            casillaE = m.group(1);
        }
        m = Pattern.compile("(?i)judicial\\s*:\\s*([\\w-]+)").matcher(c);
        if (m.find()) {
            casillaJ = m.group(1);
        }
        for (int i = 0; i < nombres.size(); i++) {
            String[] n = nombres.get(i);
            salida.add(new Abogado(lado, tipo(n[1]), n[0], null, i == 0 ? casillaE : null, i == 0 ? casillaJ : null));
        }
        return apela;
    }

    private static void cerrar(StringBuilder actual, List<String> sinCargo) {
        String n = actual.toString().strip();
        if (!n.isEmpty() && !VACIO.matcher(n).matches()) {
            sinCargo.add(n);
        }
        actual.setLength(0);
    }

    private static TipoRepresentante tipo(String rol) {
        if (rol.startsWith("PROCURADOR")) {
            return TipoRepresentante.PROCURADOR;
        }
        if (rol.startsWith("APODERAD") || rol.startsWith("REPRESENTANTE")) {
            return TipoRepresentante.APODERADO;
        }
        return TipoRepresentante.ABOGADO;
    }

    // ---------- cuadro de vistas

    private static PlanillaLeida cuadro(List<Pagina> paginas) {
        List<String> libres = textosLibres(paginas.getFirst());
        LocalDate fecha = fechaEn(libres);
        List<String> colegiado = new ArrayList<>();
        Matcher m = PRESIDIDA.matcher(norm(String.join(" ", libres)));
        String original = String.join(" ", libres).replaceAll("\\s+", " ");
        if (m.find()) {
            // Se toman del texto original (con mayúsculas y minúsculas) en las mismas posiciones
            String sinTildes = quitarTildes(original).toUpperCase(Locale.ROOT);
            for (int g = 1; g <= 3; g++) {
                int ini = sinTildes.indexOf(m.group(g));
                colegiado.add(ini < 0 ? m.group(g) : original.substring(ini, ini + m.group(g).length()).strip());
            }
        }
        List<Causa> causas = new ArrayList<>();
        for (Pagina p : paginas) {
            List<Celda> titulos = filaDeTitulos(p, t -> t.equals("MATERIA"));
            if (titulos.isEmpty()) {
                continue;
            }
            Celda exp = columna(titulos, "EXP"), materia = columna(titulos, "MATERIA"), inf = columna(titulos, "INF"),
                    hora = columna(titulos, "HORA"), dte = columna(titulos, "DEMANDANTE"), ddo = columna(titulos, "DEMANDADO");
            if (exp == null) {
                continue;
            }
            for (Fila f : filas(p, titulos.getFirst(), titulos.getFirst().y2())) {
                causas.add(new Causa(fecha, f.orden, hora == null ? null : hora(f.texto(hora)), expediente(f.lineas(exp)),
                        materia == null ? null : nulo(f.texto(materia)), null, null, null, List.of(), null, null,
                        dte == null ? List.of() : partes(f.texto(dte), null, null),
                        ddo == null ? List.of() : partes(f.texto(ddo), null, null),
                        List.of(), false, null, null, null, inf == null ? null : siNo(f.texto(inf))));
            }
        }
        return new PlanillaLeida(TipoPlanilla.CUADRO, sala(paginas), fecha == null ? List.of() : List.of(fecha),
                colegiado.size() == 3 ? colegiado : List.of(), null, causas);
    }

    // ---------- relación de audiencias

    private static PlanillaLeida relacion(List<Pagina> paginas) {
        List<Causa> causas = new ArrayList<>();
        List<LocalDate> fechas = new ArrayList<>();
        List<String> colegiado = new ArrayList<>();
        String relator = null;
        LocalDate dia = null;
        for (Pagina p : paginas) {
            // Libres y celdas en orden de lectura: el «Día de audiencia» vale para la tabla que le sigue
            List<Libre> libres = p.libres();
            for (int i = 0; i < libres.size(); i++) {
                String t = norm(libres.get(i).texto());
                if (t.startsWith("CONFORMACION DE SALA")) {
                    StringBuilder b = new StringBuilder(libres.get(i).texto());
                    for (int k = i + 1; k < libres.size() && libres.get(k).texto().contains("("); k++) {
                        b.append(' ').append(libres.get(k).texto());
                    }
                    colegiado.clear();
                    Matcher m = CONFORMACION.matcher(b.substring(b.indexOf(":") + 1));
                    while (m.find()) {
                        colegiado.add(m.group(1).replaceAll("^[\\s,]+", "").strip());
                    }
                }
                if (t.equals("RELATOR") && i > 0) {
                    relator = libres.get(i - 1).texto();
                }
            }
            List<Celda> titulos = filaDeTitulos(p, t -> t.equals("EXPEDIENTE"));
            Celda exp = columna(titulos, "EXPEDIENTE"), inf = columna(titulos, "INFORME"), hora = columna(titulos, "HORA");
            for (Libre l : libres) {
                if (norm(l.texto()).startsWith("DIA DE AUDIENCIA") || (dia == null && norm(l.texto()).startsWith(":"))) {
                    LocalDate f = fechaEn(List.of(l.texto()));
                    if (f == null) {
                        // La fecha suele ir en el trozo de la derecha («: 17 de DICIEMBRE de 2026»)
                        f = libres.stream().filter(x -> Math.abs(x.y() - l.y()) < 2 && x != l)
                                .map(x -> fechaEn(List.of(x.texto()))).filter(java.util.Objects::nonNull).findFirst().orElse(null);
                    }
                    if (f != null) {
                        dia = f;
                        if (!fechas.contains(f)) {
                            fechas.add(f);
                        }
                    }
                }
            }
            if (exp == null) {
                continue;
            }
            for (Fila f : filas(p, titulos.getFirst(), titulos.getFirst().y2())) {
                causas.add(new Causa(diaDeLaFila(p, f, dia), f.orden, hora == null ? null : hora(f.texto(hora)),
                        expediente(f.lineas(exp)), null, null, null, null, List.of(), null, null, List.of(), List.of(),
                        List.of(), false, null, null, null, inf == null ? null : siNo(f.texto(inf))));
            }
        }
        return new PlanillaLeida(TipoPlanilla.RELACION, sala(paginas), fechas,
                colegiado.size() == 3 ? colegiado : List.of(), relator, causas);
    }

    /** El último «Día de audiencia» impreso por encima de la fila, en esa página. */
    private static LocalDate diaDeLaFila(Pagina p, Fila f, LocalDate porDefecto) {
        LocalDate dia = porDefecto;
        float mejor = -1;
        for (Libre l : p.libres()) {
            if (norm(l.texto()).startsWith(":") && l.y() < f.y1 && l.y() > mejor) {
                LocalDate x = fechaEn(List.of(l.texto()));
                if (x != null) {
                    dia = x;
                    mejor = l.y();
                }
            }
        }
        return dia;
    }

    // ---------- tabla

    /** Una fila de datos: las celdas entre los bordes de la celda del número de orden. */
    private record Fila(Integer orden, float y1, float y2, List<Celda> celdas) {
        List<String> lineas(Celda columna) {
            List<String> l = new ArrayList<>();
            celdas.stream()
                    .filter(c -> c.x1() >= columna.x1() - TOL && c.x2() <= columna.x2() + TOL)
                    .sorted(Comparator.comparingDouble(Celda::y1))
                    .forEach(c -> l.addAll(c.lineas()));
            return l;
        }

        String texto(Celda columna) {
            String t = String.join(" ", lineas(columna)).replaceAll("\\s+", " ").strip();
            return VACIO.matcher(t).matches() ? "" : t;
        }
    }

    /** Filas debajo de los títulos, ancladas en la columna del número de orden. Una fila sin número sigue a la anterior. */
    private static List<Fila> filas(Pagina p, Celda columnaOrden, float debajoDe) {
        List<Celda> anclas = p.celdas().stream()
                .filter(c -> c.y1() >= debajoDe - TOL && Math.abs(c.x1() - columnaOrden.x1()) < TOL
                        && Math.abs(c.x2() - columnaOrden.x2()) < TOL)
                .sorted(Comparator.comparingDouble(Celda::y1)).toList();
        List<Fila> filas = new ArrayList<>();
        for (Celda a : anclas) {
            String t = a.texto().replaceAll("\\D", "");
            if (t.isEmpty() || !NUMERO.matcher(t).matches()) {
                continue;
            }
            List<Celda> celdas = p.celdas().stream()
                    .filter(c -> c.centroY() > a.y1() && c.centroY() < a.y2()).toList();
            filas.add(new Fila(Integer.parseInt(t), a.y1(), a.y2(), celdas));
        }
        return filas;
    }

    /** La fila de títulos (celdas en negrita a la misma altura) que contiene un título dado; ordenada de izquierda a derecha. */
    private static List<Celda> filaDeTitulos(Pagina p, Predicate<String> titulo) {
        Celda ancla = p.celdas().stream().filter(c -> c.negrita() && titulo.test(norm(c.texto()))).findFirst().orElse(null);
        if (ancla == null) {
            return List.of();
        }
        return p.celdas().stream()
                .filter(c -> c.negrita() && Math.abs(c.y1() - ancla.y1()) < TOL && Math.abs(c.y2() - ancla.y2()) < TOL)
                .sorted(Comparator.comparingDouble(Celda::x1)).toList();
    }

    private static Celda columna(List<Celda> titulos, String contiene) {
        return titulos.stream().filter(c -> norm(c.texto()).contains(contiene)).findFirst().orElse(null);
    }

    // ---------- textos

    private static List<String> textosLibres(Pagina p) {
        return p.libres().stream().map(Libre::texto).toList();
    }

    /** La sala del encabezado: «SALA LABORAL - SEDE ANEXA PUNO». */
    private static String sala(List<Pagina> paginas) {
        for (Libre l : paginas.getFirst().libres()) {
            String t = l.texto().replaceFirst("^:\\s*", "").strip();
            if (norm(t).startsWith("SALA ")) {
                return t;
            }
        }
        return null;
    }

    static LocalDate fechaEn(List<String> textos) {
        for (String t : textos) {
            Matcher m = FECHA.matcher(norm(t));
            if (m.find()) {
                try {
                    return LocalDate.of(Integer.parseInt(m.group(3)), MESES.get(m.group(2)), Integer.parseInt(m.group(1)));
                } catch (DateTimeException e) {
                    // Sigue buscando
                }
            }
        }
        return null;
    }

    static LocalTime hora(String t) {
        if (t == null) {
            return null;
        }
        Matcher m = HORA.matcher(norm(t));
        if (!m.find()) {
            return null;
        }
        int h = Integer.parseInt(m.group(1)), min = Integer.parseInt(m.group(2));
        if ("P".equals(m.group(3)) && h < 12) {
            h += 12;
        } else if ("A".equals(m.group(3)) && h == 12) {
            h = 0;
        }
        return h < 24 && min < 60 ? LocalTime.of(h, min) : null;
    }

    /** El número de expediente se imprime partido en varias líneas: se une sin espacios. */
    static String expediente(List<String> lineas) {
        String e = String.join("", lineas).replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        return e.isEmpty() ? null : e;
    }

    /** Varias partes van separadas por «/»; los documentos, en el mismo orden. */
    private static List<Parte> partes(String nombres, String documentos, String domicilio) {
        List<String> n = partir(nombres, "/");
        List<String> d = documentos == null ? List.of() : partir(documentos, "[/\\s]+");
        List<Parte> partes = new ArrayList<>();
        for (int i = 0; i < n.size(); i++) {
            String doc = d.size() == n.size() ? d.get(i) : (i == 0 && d.size() == 1 ? d.getFirst() : null);
            partes.add(new Parte(n.get(i), doc, domicilio));
        }
        return partes;
    }

    private static List<String> partir(String t, String separador) {
        if (t == null || t.isBlank()) {
            return List.of();
        }
        return Arrays.stream(t.split(separador)).map(s -> s.replaceAll("\\s+", " ").strip())
                .filter(s -> !s.isEmpty() && !VACIO.matcher(s).matches()).toList();
    }

    private static Boolean siNo(String t) {
        String n = norm(t);
        if (n.equals("S") || n.equals("SI")) {
            return true;
        }
        if (n.equals("N") || n.equals("NO")) {
            return false;
        }
        return null;
    }

    private static String primero(String t) {
        List<String> l = partir(t, "[/\\s]+");
        return l.isEmpty() ? null : l.getFirst();
    }

    private static boolean esMayusculas(String t) {
        return t.chars().anyMatch(Character::isLetter) && t.equals(t.toUpperCase(Locale.ROOT));
    }

    private static String nulo(String t) {
        return t == null || t.isBlank() || VACIO.matcher(t).matches() ? null : t.replaceAll("\\s+", " ").strip();
    }

    static String quitarTildes(String t) {
        return Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Sin tildes, en mayúsculas y con los espacios simples, para comparar. */
    static String norm(String t) {
        if (t == null) {
            return "";
        }
        // «°» y «º» se conservan: separan «N° ORDEN»
        return quitarTildes(t).toUpperCase(Locale.ROOT).replace('º', '°').replaceAll("[ \\t]+", " ").strip();
    }
}
