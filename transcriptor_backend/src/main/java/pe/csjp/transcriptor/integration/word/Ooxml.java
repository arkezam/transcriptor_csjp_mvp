package pe.csjp.transcriptor.integration.word;

import java.util.List;

/** Trozos de WordprocessingML escritos como texto: más legibles que la cadena de objetos de docx4j. */
final class Ooxml {

    static final String NS_W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    static final String NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    static final String XMLNS = "xmlns:w=\"" + NS_W + "\" xmlns:r=\"" + NS_R + "\"";

    private Ooxml() {
    }

    /** Formato de un trozo de texto. sz en medios puntos (22 = 11 pt). */
    record Formato(boolean negrita, boolean subrayado, boolean superindice, String color, Integer sz) {
        static final Formato NORMAL = new Formato(false, false, false, null, null);
        static final Formato NEGRITA = new Formato(true, false, false, null, null);

        static Formato negrita(boolean b) {
            return b ? NEGRITA : NORMAL;
        }
    }

    /** Formato de párrafo. antes y despues en veinteavos de punto; alineacion: both, left, center, right. */
    record Parrafo(int antes, int despues, String alineacion, boolean juntoAlSiguiente) {
        static final Parrafo NORMAL = new Parrafo(0, 160, "both", false);

        static Parrafo izquierda(int despues) {
            return new Parrafo(0, despues, "left", false);
        }

        Parrafo despues(int d) {
            return new Parrafo(antes, d, alineacion, juntoAlSiguiente);
        }

        Parrafo antes(int a) {
            return new Parrafo(a, despues, alineacion, juntoAlSiguiente);
        }

        Parrafo conSiguiente() {
            return new Parrafo(antes, despues, alineacion, true);
        }
    }

    static String r(String texto, Formato f) {
        StringBuilder pr = new StringBuilder();
        if (f.negrita()) pr.append("<w:b/>");
        if (f.subrayado()) pr.append("<w:u w:val=\"single\"/>");
        if (f.superindice()) pr.append("<w:vertAlign w:val=\"superscript\"/>");
        if (f.color() != null) pr.append("<w:color w:val=\"").append(f.color()).append("\"/>");
        if (f.sz() != null) pr.append("<w:sz w:val=\"").append(f.sz()).append("\"/><w:szCs w:val=\"").append(f.sz()).append("\"/>");
        return "<w:r>" + (pr.isEmpty() ? "" : "<w:rPr>" + pr + "</w:rPr>")
                + "<w:t xml:space=\"preserve\">" + escapar(texto) + "</w:t></w:r>";
    }

    static String p(String runs, Parrafo f) {
        return p(runs, f, null);
    }

    /** Tabulación: tipo left, right o center; guiones: relleno de guiones hasta la tabulación. */
    record Tab(String tipo, int pos, boolean guiones) {
    }

    /** Sangría izquierda y francesa (colgante) en twips, y tabulaciones propias del párrafo. */
    record Sangria(int izquierda, int colgante, List<Tab> tabs) {
    }

    /** Párrafo con sangría; los hijos de w:pPr van en el orden que exige el esquema. */
    static String p(String runs, Parrafo f, Sangria s) {
        StringBuilder pr = new StringBuilder("<w:pPr>");
        if (f.juntoAlSiguiente()) pr.append("<w:keepNext/>");
        if (s != null && !s.tabs().isEmpty()) {
            pr.append("<w:tabs>");
            for (Tab t : s.tabs()) {
                pr.append("<w:tab w:val=\"").append(t.tipo()).append('"').append(t.guiones() ? " w:leader=\"hyphen\"" : "")
                        .append(" w:pos=\"").append(t.pos()).append("\"/>");
            }
            pr.append("</w:tabs>");
        }
        pr.append("<w:spacing w:before=\"").append(f.antes()).append("\" w:after=\"").append(f.despues())
                .append("\" w:line=\"264\" w:lineRule=\"auto\"/>");
        if (s != null) {
            pr.append("<w:ind w:left=\"").append(s.izquierda()).append('"')
                    .append(s.colgante() > 0 ? " w:hanging=\"" + s.colgante() + "\"" : "").append("/>");
        }
        pr.append("<w:jc w:val=\"").append(f.alineacion()).append("\"/></w:pPr>");
        return "<w:p>" + pr + runs + "</w:p>";
    }

    /** Salto a la siguiente tabulación. */
    static String tab() {
        return "<w:r><w:tab/></w:r>";
    }

    /** Llamada a una nota al pie de Word. */
    static String llamadaNota(int id) {
        return "<w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr><w:footnoteReference w:id=\"" + id + "\"/></w:r>";
    }

    /** Celda. span: columnas que ocupa; fondo: color hex o null. */
    static String celda(int ancho, String parrafos, int span, String fondo) {
        return "<w:tc><w:tcPr><w:tcW w:w=\"" + ancho + "\" w:type=\"dxa\"/>"
                + (span > 1 ? "<w:gridSpan w:val=\"" + span + "\"/>" : "")
                + (fondo != null ? "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"" + fondo + "\"/>" : "")
                + "</w:tcPr>" + parrafos + "</w:tc>";
    }

    /** Fila. cabecera: se repite en cada página; sinPartir: no se corta entre páginas. */
    static String fila(String celdas, boolean cabecera, boolean sinPartir) {
        String pr = (sinPartir ? "<w:cantSplit/>" : "") + (cabecera ? "<w:tblHeader/>" : "");
        return "<w:tr>" + (pr.isEmpty() ? "" : "<w:trPr>" + pr + "</w:trPr>") + celdas + "</w:tr>";
    }

    static String tabla(int[] columnas, String filas) {
        int total = 0;
        StringBuilder grid = new StringBuilder();
        for (int c : columnas) {
            total += c;
            grid.append("<w:gridCol w:w=\"").append(c).append("\"/>");
        }
        StringBuilder bordes = new StringBuilder();
        for (String b : new String[]{"top", "left", "bottom", "right", "insideH", "insideV"}) {
            bordes.append("<w:").append(b).append(" w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"808080\"/>");
        }
        return "<w:tbl><w:tblPr><w:tblW w:w=\"" + total + "\" w:type=\"dxa\"/><w:tblBorders>" + bordes + "</w:tblBorders>"
                + "<w:tblLayout w:type=\"fixed\"/><w:tblCellMar><w:top w:w=\"50\" w:type=\"dxa\"/><w:left w:w=\"100\" w:type=\"dxa\"/>"
                + "<w:bottom w:w=\"50\" w:type=\"dxa\"/><w:right w:w=\"100\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr>"
                + "<w:tblGrid>" + grid + "</w:tblGrid>" + filas + "</w:tbl>";
    }

    /** Campo de Word (PAGE, NUMPAGES). */
    static String campo(String instruccion, Formato f) {
        String pr = f.sz() == null ? "" : "<w:rPr><w:sz w:val=\"" + f.sz() + "\"/><w:szCs w:val=\"" + f.sz() + "\"/></w:rPr>";
        return "<w:r>" + pr + "<w:fldChar w:fldCharType=\"begin\"/></w:r><w:r>" + pr + "<w:instrText xml:space=\"preserve\"> "
                + instruccion + " </w:instrText></w:r><w:r>" + pr + "<w:fldChar w:fldCharType=\"separate\"/></w:r><w:r>" + pr
                + "<w:t>1</w:t></w:r><w:r>" + pr + "<w:fldChar w:fldCharType=\"end\"/></w:r>";
    }

    static String escapar(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                default -> {
                    // XML 1.0 no admite caracteres de control salvo tab y saltos
                    if (c >= 0x20 || c == '\t') b.append(c);
                    else if (c == '\n' || c == '\r') b.append(' ');
                }
            }
        }
        return b.toString();
    }
}
