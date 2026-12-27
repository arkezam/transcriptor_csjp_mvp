package pe.csjp.transcriptor.integration.intranet;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Arma un PDF con títulos sueltos y una tabla de bordes dibujados, como los de la intranet, para
 * probar la lectura sin usar planillas reales. Cada borde se dibuja por separado, celda por celda.
 */
final class PdfDePrueba {

    private static final float ALTO_LINEA = 9;
    private static final float TAM = 7;

    private final List<String[]> titulos = new ArrayList<>();
    private final List<List<List<String>>> filas = new ArrayList<>();
    private final List<Boolean> negritas = new ArrayList<>();
    private float[] anchos;

    PdfDePrueba titulo(String texto) {
        titulos.add(new String[]{texto});
        return this;
    }

    PdfDePrueba columnas(float... anchos) {
        this.anchos = anchos;
        return this;
    }

    /** Una fila; cada celda es una lista de líneas. */
    @SafeVarargs
    final PdfDePrueba fila(boolean negrita, List<String>... celdas) {
        filas.add(List.of(celdas));
        negritas.add(negrita);
        return this;
    }

    byte[] pdf() throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
            doc.addPage(page);
            PDType1Font normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font negrita = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            float alto = page.getMediaBox().getHeight();
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = 40;
                for (String[] t : titulos) {
                    texto(cs, negrita, 9, 30, alto - y, t[0]);
                    y += 16;
                }
                y += 10;
                for (int f = 0; f < filas.size(); f++) {
                    List<List<String>> fila = filas.get(f);
                    int lineas = fila.stream().mapToInt(List::size).max().orElse(1);
                    float h = lineas * ALTO_LINEA + 6;
                    float x = 30;
                    for (int c = 0; c < anchos.length; c++) {
                        // Borde superior e izquierdo de cada celda; el derecho y el inferior los cierra la vecina
                        linea(cs, x, alto - y, x + anchos[c], alto - y);
                        linea(cs, x, alto - y, x, alto - y - h);
                        List<String> celda = c < fila.size() ? fila.get(c) : List.of();
                        for (int l = 0; l < celda.size(); l++) {
                            texto(cs, negritas.get(f) ? negrita : normal, TAM, x + 2, alto - y - 8 - l * ALTO_LINEA, celda.get(l));
                        }
                        x += anchos[c];
                    }
                    linea(cs, x, alto - y, x, alto - y - h);
                    y += h;
                }
                float total = 0;
                for (float a : anchos) {
                    total += a;
                }
                linea(cs, 30, alto - y, 30 + total, alto - y);
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static void texto(PDPageContentStream cs, PDType1Font f, float tam, float x, float y, String t) throws IOException {
        cs.beginText();
        cs.setFont(f, tam);
        cs.newLineAtOffset(x, y);
        cs.showText(t);
        cs.endText();
    }

    private static void linea(PDPageContentStream cs, float x1, float y1, float x2, float y2) throws IOException {
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }
}
