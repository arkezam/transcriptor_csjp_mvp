package pe.csjp.transcriptor.integration.intranet;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lee un PDF con tablas de bordes dibujados (como los que emite la intranet con dompdf) y lo
 * devuelve como celdas: cada letra va a la celda que la encierra entre sus cuatro bordes. Así no
 * importa que el texto de una celda se desborde sobre la vecina ni que una fila ocupe varias
 * líneas. Lo que no está dentro de una celda (títulos, fecha) queda como texto libre.
 */
public final class CeldasPdf {

    /** Coordenadas en puntos, con y hacia abajo desde el borde superior de la página. */
    public record Celda(int pagina, float x1, float y1, float x2, float y2, List<String> lineas, boolean negrita) {
        public String texto() {
            return String.join(" ", lineas).replaceAll("\\s+", " ").strip();
        }
        public float centroX() {
            return (x1 + x2) / 2;
        }
        public float centroY() {
            return (y1 + y2) / 2;
        }
        public boolean vacia() {
            return texto().isEmpty();
        }
    }

    /** Una línea de texto fuera de las tablas. */
    public record Libre(int pagina, float x, float y, String texto, boolean negrita) {
    }

    public record Pagina(int numero, float ancho, float alto, List<Celda> celdas, List<Libre> libres) {
    }

    private record Glifo(String c, float x, float y, float ancho, float tam, boolean negrita) {
        float centroX() {
            return x + ancho / 2;
        }
        /** Centro vertical aproximado: la línea base menos un tercio del tamaño de letra. */
        float centroY() {
            return y - tam / 3;
        }
    }

    /** Tramo de borde; horizontal: y1 == y2. */
    private record Tramo(float a1, float a2, float fijo) {
        boolean cubre(float v) {
            return v >= a1 - TOL && v <= a2 + TOL;
        }
    }

    private static final float TOL = 1.2f;

    private CeldasPdf() {
    }

    public static List<Pagina> leer(byte[] pdf) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            List<Pagina> paginas = new ArrayList<>();
            List<List<Glifo>> glifos = glifos(doc);
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                PDPage p = doc.getPage(i);
                Bordes b = new Bordes(p);
                b.processPage(p);
                paginas.add(armar(i + 1, p.getMediaBox().getWidth(), p.getMediaBox().getHeight(),
                        glifos.get(i), unir(b.horizontales), unir(b.verticales)));
            }
            return paginas;
        }
    }

    private static List<List<Glifo>> glifos(PDDocument doc) throws IOException {
        List<List<Glifo>> porPagina = new ArrayList<>();
        for (int i = 0; i < doc.getNumberOfPages(); i++) {
            porPagina.add(new ArrayList<>());
        }
        PDFTextStripper s = new PDFTextStripper() {
            @Override
            protected void processTextPosition(TextPosition t) {
                String c = t.getUnicode();
                if (c == null || c.isEmpty()) {
                    return;
                }
                String fuente = t.getFont() == null || t.getFont().getName() == null ? "" : t.getFont().getName();
                porPagina.get(getCurrentPageNo() - 1).add(new Glifo(c, t.getXDirAdj(), t.getYDirAdj(),
                        t.getWidthDirAdj(), t.getFontSizeInPt(), fuente.toLowerCase().contains("bold")));
            }

            @Override
            protected void writeString(String text, List<TextPosition> textPositions) {
                // Solo interesan las letras con su posición
            }

            @Override
            protected void writeLineSeparator() {
            }

            @Override
            protected void writeWordSeparator() {
            }
        };
        s.setSortByPosition(false);
        s.writeText(doc, Writer.nullWriter());
        return porPagina;
    }

    /** Une los tramos colineales que se tocan: dompdf dibuja cada borde por columnas de la grilla. */
    private static List<Tramo> unir(List<Tramo> tramos) {
        List<Tramo> orden = new ArrayList<>(tramos);
        orden.sort(Comparator.comparingDouble((Tramo t) -> t.fijo).thenComparingDouble(t -> t.a1));
        List<Tramo> unidos = new ArrayList<>();
        for (Tramo t : orden) {
            Tramo u = unidos.isEmpty() ? null : unidos.getLast();
            if (u != null && Math.abs(u.fijo - t.fijo) < 0.8f && t.a1 <= u.a2 + TOL) {
                unidos.set(unidos.size() - 1, new Tramo(u.a1, Math.max(u.a2, t.a2), u.fijo));
            } else {
                unidos.add(t);
            }
        }
        return unidos;
    }

    private static Pagina armar(int numero, float ancho, float alto, List<Glifo> glifos,
                                List<Tramo> horizontales, List<Tramo> verticales) {
        Map<String, List<Glifo>> porCelda = new LinkedHashMap<>();
        Map<String, float[]> rect = new LinkedHashMap<>();
        List<Glifo> sueltos = new ArrayList<>();
        for (Glifo g : glifos) {
            float cx = g.centroX(), cy = g.centroY();
            Float izq = cercano(verticales, cx, cy, true);
            Float der = cercano(verticales, cx, cy, false);
            Float arr = cercano(horizontales, cy, cx, true);
            Float aba = cercano(horizontales, cy, cx, false);
            if (izq == null || der == null || arr == null || aba == null) {
                sueltos.add(g);
                continue;
            }
            String clave = Math.round(izq) + ":" + Math.round(arr) + ":" + Math.round(der) + ":" + Math.round(aba);
            porCelda.computeIfAbsent(clave, k -> new ArrayList<>()).add(g);
            rect.putIfAbsent(clave, new float[]{izq, arr, der, aba});
        }
        List<Celda> celdas = new ArrayList<>();
        porCelda.forEach((clave, gs) -> {
            float[] r = rect.get(clave);
            List<String> lineas = new ArrayList<>();
            boolean negrita = gs.stream().filter(g -> !g.c.isBlank()).allMatch(Glifo::negrita);
            for (List<Glifo> l : lineas(gs)) {
                lineas.add(texto(l));
            }
            lineas.removeIf(String::isBlank);
            celdas.add(new Celda(numero, r[0], r[1], r[2], r[3], lineas, negrita));
        });
        celdas.sort(Comparator.comparingDouble(Celda::y1).thenComparingDouble(Celda::x1));
        List<Libre> libres = new ArrayList<>();
        for (List<Glifo> l : lineas(sueltos)) {
            // Una línea libre puede tener trozos separados (izquierda y derecha del encabezado)
            List<Glifo> trozo = new ArrayList<>();
            for (Glifo g : l) {
                if (!trozo.isEmpty()) {
                    Glifo u = trozo.getLast();
                    if (g.x - (u.x + u.ancho) > Math.max(12, g.tam * 2.5f)) {
                        agregarLibre(libres, numero, trozo);
                        trozo = new ArrayList<>();
                    }
                }
                trozo.add(g);
            }
            agregarLibre(libres, numero, trozo);
        }
        return new Pagina(numero, ancho, alto, celdas, libres);
    }

    private static void agregarLibre(List<Libre> libres, int pagina, List<Glifo> trozo) {
        String t = texto(trozo).strip();
        if (!t.isEmpty()) {
            libres.add(new Libre(pagina, trozo.getFirst().x, trozo.getFirst().y, t,
                    trozo.stream().filter(g -> !g.c.isBlank()).allMatch(Glifo::negrita)));
        }
    }

    /**
     * El borde más cercano a un lado del punto (v en el eje que cruza el borde, otro en el eje del
     * borde) que lo cubre.
     */
    private static Float cercano(List<Tramo> tramos, float v, float otro, boolean antes) {
        Float mejor = null;
        for (Tramo t : tramos) {
            if (!t.cubre(otro)) {
                continue;
            }
            if (antes ? t.fijo <= v : t.fijo >= v) {
                if (mejor == null || (antes ? t.fijo > mejor : t.fijo < mejor)) {
                    mejor = t.fijo;
                }
            }
        }
        return mejor;
    }

    /** Agrupa las letras en líneas (misma línea base) ordenadas de arriba abajo e izquierda a derecha. */
    private static List<List<Glifo>> lineas(List<Glifo> gs) {
        List<Glifo> orden = new ArrayList<>(gs);
        orden.sort(Comparator.comparingDouble(Glifo::y).thenComparingDouble(Glifo::x));
        List<List<Glifo>> lineas = new ArrayList<>();
        for (Glifo g : orden) {
            List<Glifo> l = lineas.isEmpty() ? null : lineas.getLast();
            if (l != null && Math.abs(l.getFirst().y - g.y) < Math.max(1.5f, g.tam * 0.45f)) {
                l.add(g);
            } else {
                lineas.add(new ArrayList<>(List.of(g)));
            }
        }
        for (List<Glifo> l : lineas) {
            l.sort(Comparator.comparingDouble(Glifo::x));
        }
        return lineas;
    }

    private static String texto(List<Glifo> linea) {
        StringBuilder b = new StringBuilder();
        Glifo previo = null;
        for (Glifo g : linea) {
            if (previo != null && !g.c.isBlank() && !previo.c.isBlank()
                    && g.x - (previo.x + previo.ancho) > g.tam * 0.2f) {
                b.append(' ');
            }
            b.append(g.c);
            previo = g;
        }
        return b.toString().replace('\u00A0', ' ').replaceAll("\\s+", " ").strip();
    }

    /** Recoge los bordes: trazos rectos y rectángulos rellenos muy delgados. */
    private static final class Bordes extends PDFGraphicsStreamEngine {
        private final float alto;
        private final List<Point2D> puntos = new ArrayList<>();
        private final List<float[]> rectangulos = new ArrayList<>();
        private Point2D actual = new Point2D.Float();
        final List<Tramo> horizontales = new ArrayList<>();
        final List<Tramo> verticales = new ArrayList<>();

        Bordes(PDPage p) {
            super(p);
            alto = p.getMediaBox().getHeight();
        }

        @Override
        public void appendRectangle(Point2D a, Point2D b, Point2D c, Point2D d) {
            rectangulos.add(new float[]{(float) Math.min(a.getX(), c.getX()), (float) Math.min(a.getY(), c.getY()),
                    (float) Math.max(a.getX(), c.getX()), (float) Math.max(a.getY(), c.getY())});
        }

        @Override
        public void moveTo(float x, float y) {
            puntos.add(null);
            puntos.add(new Point2D.Float(x, y));
            actual = new Point2D.Float(x, y);
        }

        @Override
        public void lineTo(float x, float y) {
            puntos.add(new Point2D.Float(x, y));
            actual = new Point2D.Float(x, y);
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            puntos.add(null);
            actual = new Point2D.Float(x3, y3);
        }

        @Override
        public Point2D getCurrentPoint() {
            return actual;
        }

        @Override
        public void closePath() {
        }

        @Override
        public void endPath() {
            puntos.clear();
            rectangulos.clear();
        }

        @Override
        public void strokePath() {
            for (int i = 1; i < puntos.size(); i++) {
                Point2D a = puntos.get(i - 1), b = puntos.get(i);
                if (a != null && b != null) {
                    tramo((float) a.getX(), (float) a.getY(), (float) b.getX(), (float) b.getY());
                }
            }
            for (float[] r : rectangulos) {
                tramo(r[0], r[1], r[2], r[1]);
                tramo(r[0], r[3], r[2], r[3]);
                tramo(r[0], r[1], r[0], r[3]);
                tramo(r[2], r[1], r[2], r[3]);
            }
            endPath();
        }

        @Override
        public void fillPath(int windingRule) {
            // Un relleno muy delgado es un borde; uno ancho es el fondo de la celda
            for (float[] r : rectangulos) {
                if (r[2] - r[0] < 1.5f) {
                    tramo((r[0] + r[2]) / 2, r[1], (r[0] + r[2]) / 2, r[3]);
                } else if (r[3] - r[1] < 1.5f) {
                    tramo(r[0], (r[1] + r[3]) / 2, r[2], (r[1] + r[3]) / 2);
                }
            }
            endPath();
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            strokePath();
        }

        @Override
        public void clip(int windingRule) {
        }

        @Override
        public void drawImage(PDImage pdImage) {
        }

        @Override
        public void shadingFill(COSName shadingName) {
        }

        private void tramo(float x1, float y1, float x2, float y2) {
            // y hacia abajo, como el texto
            float ya = alto - y1, yb = alto - y2;
            if (Math.abs(ya - yb) < 0.6f && Math.abs(x2 - x1) > 2) {
                horizontales.add(new Tramo(Math.min(x1, x2), Math.max(x1, x2), (ya + yb) / 2));
            } else if (Math.abs(x1 - x2) < 0.6f && Math.abs(yb - ya) > 2) {
                verticales.add(new Tramo(Math.min(ya, yb), Math.max(ya, yb), (x1 + x2) / 2));
            }
        }
    }
}
