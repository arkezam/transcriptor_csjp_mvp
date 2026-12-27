package pe.csjp.transcriptor.integration.word;

import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.JAXBException;
import lombok.extern.slf4j.Slf4j;
import org.docx4j.TraversalUtil;
import org.docx4j.XmlUtils;
import org.docx4j.openpackaging.exceptions.Docx4JException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.Part;
import org.docx4j.openpackaging.exceptions.InvalidFormatException;
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart;
import org.docx4j.openpackaging.parts.WordprocessingML.FootnotesPart;
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.model.structure.SectionWrapper;
import org.docx4j.wml.CTFootnotes;
import org.docx4j.wml.CTFtnEdn;
import org.docx4j.wml.ContentAccessor;
import org.docx4j.wml.Document;
import org.docx4j.wml.Drawing;
import org.docx4j.wml.FldChar;
import org.docx4j.wml.P;
import org.docx4j.wml.Pict;
import org.docx4j.wml.Text;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.dto.acta.ActaDocumento;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Dato;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Fila;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Seccion;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Trozo;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.integration.word.Ooxml.Formato;
import pe.csjp.transcriptor.integration.word.Ooxml.Parrafo;
import pe.csjp.transcriptor.integration.word.Ooxml.Sangria;
import pe.csjp.transcriptor.integration.word.Ooxml.Tab;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static pe.csjp.transcriptor.integration.word.Ooxml.llamadaNota;
import static pe.csjp.transcriptor.integration.word.Ooxml.p;
import static pe.csjp.transcriptor.integration.word.Ooxml.r;
import static pe.csjp.transcriptor.integration.word.Ooxml.tab;

/**
 * Llena la plantilla Word (el «contorno») con el acta. La plantilla la edita Relatoría: membrete,
 * logo, márgenes y fuente. El servidor solo reemplaza los marcadores ${...} y pone el cuerpo del
 * acta donde está ${CUERPO}.
 */
@Slf4j
@Component
public class GeneradorWord {

    /** Marcadores que entiende la plantilla. */
    public static final Map<String, String> MARCADORES = marcadores();
    public static final String CUERPO = "CUERPO";
    public static final String MARCA_BORRADOR = "MARCA_BORRADOR";
    static final String TEXTO_BORRADOR = "BORRADOR GENERADO CON ASISTENCIA DE IA. REQUIERE VALIDACIÓN DE RELATORÍA";

    private static final Pattern MARCADOR = Pattern.compile("\\$\\{([A-Z_]+)}");
    private static final String FALTA = "________";
    private static final int ANCHO_PROTOTIPO = 9070;

    private static Map<String, String> marcadores() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(CUERPO, "Cuerpo del acta. Va solo, en un párrafo propio del documento.");
        m.put("EXPEDIENTE", "Número de expediente.");
        m.put("SALA", "Nombre de la sala.");
        m.put("SEDE", "Ciudad de la sede.");
        m.put("CORTE", "Nombre de la corte.");
        m.put("FECHA", "Fecha de la audiencia en letras.");
        m.put("PROCEDENCIA", "Juzgado de origen (para el encabezado: «PROCEDE: …»).");
        m.put(MARCA_BORRADOR, "Aviso de borrador; queda vacío cuando el acta está validada.");
        return m;
    }

    /** Genera el .docx del acta. */
    public byte[] generar(ActaDocumento d, byte[] plantilla) {
        try {
            WordprocessingMLPackage pkg = cargar(plantilla);
            MainDocumentPart principal = pkg.getMainDocumentPart();

            Map<String, String> valores = Map.of(
                    "EXPEDIENTE", nn(d.expediente()), "SALA", nn(d.sala()), "SEDE", nn(d.sede()),
                    "CORTE", nn(d.corte()), "FECHA", nn(d.fecha()), "PROCEDENCIA", nn(dato(d, "PROCEDENCIA")),
                    MARCA_BORRADOR, d.borrador() ? TEXTO_BORRADOR : "");

            Lugar lugarCuerpo = buscarCuerpo(principal);
            Set<String> usados = new HashSet<>();
            for (ContentAccessor parte : partesConTexto(pkg)) {
                reemplazar(parte.getContent(), valores, lugarCuerpo == null ? null : lugarCuerpo.p(), usados);
            }

            List<Object> cuerpo = new ArrayList<>();
            if (d.borrador() && !usados.contains(MARCA_BORRADOR)) {
                // La plantilla no tiene dónde avisar que es borrador: el aviso va al inicio del cuerpo
                cuerpo.addAll(desdeXml(p(r(TEXTO_BORRADOR, new Formato(true, false, false, "B00020", 16)),
                        new Parrafo(0, 120, "center", false))));
            }
            // Nota al pie de Word solo si el acta tiene dónde llamarla (las versiones antiguas no la tienen)
            boolean llamada = d.apertura().stream().anyMatch(t -> t.origen() == ActaDocumento.Origen.NOTA);
            int idNota = d.notaPie() == null || !llamada ? -1 : agregarNota(principal, d.notaPie());
            cuerpo.addAll(desdeXml(cuerpoXml(d, anchoUtil(pkg), idNota)));
            if (lugarCuerpo != null) {
                int i = lugarCuerpo.lista().indexOf(lugarCuerpo.elemento());
                lugarCuerpo.lista().remove(i);
                lugarCuerpo.lista().addAll(i, cuerpo);
            } else {
                principal.getContent().addAll(cuerpo);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pkg.save(out);
            return out.toByteArray();
        } catch (Docx4JException | JAXBException e) {
            throw new ProcesamientoException("No se pudo generar el Word del acta: " + e.getMessage(), e, false);
        }
    }

    private static String dato(ActaDocumento d, String etiqueta) {
        return d.tabla().stream().filter(x -> etiqueta.equals(x.etiqueta())).map(Dato::valor).findFirst().orElse(null);
    }

    /** Revisa que una plantilla subida se pueda usar: abre en docx4j y tiene ${CUERPO}. */
    public void verificarPlantilla(byte[] plantilla) {
        WordprocessingMLPackage pkg;
        try {
            pkg = cargar(plantilla);
        } catch (Docx4JException | RuntimeException e) {
            throw new SolicitudInvalidaException("El archivo no es un documento Word (.docx) válido.");
        }
        if (buscarCuerpo(pkg.getMainDocumentPart()) == null) {
            throw new SolicitudInvalidaException("La plantilla no tiene el marcador ${CUERPO} en un párrafo propio: "
                    + "es donde va el contenido del acta.");
        }
    }

    // ---------- cuerpo del acta

    /** Sangría de las intervenciones: el tiempo va a la izquierda y el texto después. */
    private static final int SANGRIA = 850;
    /** Bloque de datos (EXPEDIENTE : …) y datos de la parte acreditada (Abogado(a) : …). */
    private static final int ETIQUETA_DATOS = 2550;
    private static final int ETIQUETA_PARTE = 2400;
    private static final Formato PENDIENTE = new Formato(true, false, false, "B00020", null);

    /**
     * El cuerpo como en las actas de la Sala: párrafos justificados que terminan con guiones hasta
     * el margen, «01:15  Director de debates: texto.-----» y la nota al pie junto a «Jueces Superiores».
     */
    private static String cuerpoXml(ActaDocumento d, int ancho, int idNota) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < d.titulo().size(); i++) {
            boolean ultimo = i == d.titulo().size() - 1;
            b.append(p(r(d.titulo().get(i), new Formato(true, false, false, null, 24)),
                    new Parrafo(0, ultimo ? 240 : 0, "center", false)));
        }

        Sangria datos = new Sangria(ETIQUETA_DATOS + 285, ETIQUETA_DATOS + 285, List.of(new Tab("left", ETIQUETA_DATOS, false)));
        for (Dato x : d.tabla()) {
            b.append(p(r(x.etiqueta(), Formato.NEGRITA) + tab() + r(": " + (x.valor() == null ? FALTA : x.valor()), Formato.NORMAL),
                    Parrafo.izquierda(120), datos));
        }

        Sangria guiones = new Sangria(0, 0, List.of(new Tab("right", ancho, true)));
        b.append(p(trozos(d.apertura(), idNota) + tab(), Parrafo.NORMAL, guiones));
        Sangria lista = new Sangria(720, 360, List.of(new Tab("left", 720, false)));
        for (int i = 0; i < d.jueces().size(); i++) {
            boolean ultimo = i == d.jueces().size() - 1;
            b.append(p(r((i + 1) + ".", Formato.NORMAL) + tab() + trozos(d.jueces().get(i), idNota),
                    Parrafo.NORMAL.despues(ultimo ? 160 : 40), lista));
        }
        for (List<Trozo> parrafo : d.parrafos()) {
            b.append(p(trozos(parrafo, idNota) + tab(), Parrafo.NORMAL, guiones));
        }

        Sangria entrada = new Sangria(SANGRIA, SANGRIA, List.of(new Tab("left", SANGRIA, false), new Tab("right", ancho, true)));
        Sangria seguido = new Sangria(SANGRIA, 0, List.of(new Tab("right", ancho, true)));
        for (Seccion s : d.secciones()) {
            b.append(p(r(s.titulo().toUpperCase(), Formato.NEGRITA), new Parrafo(120, 120, "left", true)));
            for (Fila x : s.filas()) {
                b.append(x.esParte() ? bloqueParte(x) : intervencion(x, entrada, seguido));
            }
        }

        b.append(p(trozos(d.cierre(), idNota) + tab(), Parrafo.NORMAL.antes(120), guiones));
        if (d.notaPie() != null && idNota < 0) {
            // Sin nota al pie de Word: la nota va al final, como antes
            b.append(p(r("1", new Formato(false, false, true, null, 18)) + r(" " + d.notaPie(), new Formato(false, false, false, null, 18)),
                    Parrafo.NORMAL.antes(240)));
        }
        return b.toString();
    }

    /** «01:15  Director de debates: texto.-----»; los párrafos siguientes, con la misma sangría. */
    private static String intervencion(Fila x, Sangria entrada, Sangria seguido) {
        StringBuilder c = new StringBuilder();
        String cabeza = r(nn(x.tiempo()), Formato.NORMAL) + tab() + r(nn(x.quien()) + ":", Formato.NEGRITA);
        if (x.parrafos().isEmpty()) {
            return p(cabeza + r(" [PENDIENTE DE REDACTAR]", PENDIENTE) + tab(), Parrafo.NORMAL, entrada);
        }
        for (int i = 0; i < x.parrafos().size(); i++) {
            String texto = r((i == 0 ? " " : "") + x.parrafos().get(i), Formato.NORMAL) + tab();
            c.append(i == 0 ? p(cabeza + texto, Parrafo.NORMAL, entrada) : p(texto, Parrafo.NORMAL, seguido));
        }
        return c.toString();
    }

    /** «PARTE DEMANDADA» y, debajo, «Abogado(a) : …», «Colegiatura : …». */
    private static String bloqueParte(Fila x) {
        StringBuilder c = new StringBuilder(p(r(x.parte(), Formato.NEGRITA), new Parrafo(60, 60, "left", !x.datos().isEmpty()),
                new Sangria(SANGRIA, 0, List.of())));
        Sangria fila = new Sangria(SANGRIA + ETIQUETA_PARTE + 200, ETIQUETA_PARTE + 200,
                List.of(new Tab("left", SANGRIA + ETIQUETA_PARTE, false)));
        for (int i = 0; i < x.datos().size(); i++) {
            Dato dato = x.datos().get(i);
            boolean ultimo = i == x.datos().size() - 1;
            c.append(p(r(dato.etiqueta(), Formato.NORMAL) + tab() + r(": " + (dato.valor() == null ? FALTA : dato.valor()), Formato.NORMAL),
                    new Parrafo(0, ultimo ? 160 : 0, "left", !ultimo), fila));
        }
        return c.toString();
    }

    private static String trozos(List<Trozo> l, int idNota) {
        StringBuilder b = new StringBuilder();
        for (Trozo t : l) {
            if (t.origen() == ActaDocumento.Origen.NOTA) {
                b.append(idNota >= 0 ? llamadaNota(idNota) : r(nn(t.texto()), new Formato(false, false, true, null, null)));
            } else {
                b.append(r(t.texto() == null ? FALTA : t.texto(), Formato.negrita(t.negrita())));
            }
        }
        return b.toString();
    }

    /**
     * Agrega la nota al pie al documento (crea la parte de notas si la plantilla no la tiene) y
     * devuelve su número.
     */
    private static int agregarNota(MainDocumentPart principal, String texto) throws JAXBException, InvalidFormatException {
        FootnotesPart parte = principal.getFootnotesPart();
        if (parte == null) {
            parte = new FootnotesPart();
            parte.setJaxbElement((CTFootnotes) XmlUtils.unwrap(XmlUtils.unmarshalString("<w:footnotes " + Ooxml.XMLNS + ">"
                    + "<w:footnote w:type=\"separator\" w:id=\"-1\"><w:p><w:pPr><w:spacing w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/></w:pPr>"
                    + "<w:r><w:separator/></w:r></w:p></w:footnote>"
                    + "<w:footnote w:type=\"continuationSeparator\" w:id=\"0\"><w:p><w:pPr><w:spacing w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/></w:pPr>"
                    + "<w:r><w:continuationSeparator/></w:r></w:p></w:footnote></w:footnotes>")));
            principal.addTargetPart(parte);
        }
        CTFootnotes notas = parte.getJaxbElement();
        int id = Math.max(1, notas.getFootnote().stream()
                .map(CTFtnEdn::getId).filter(java.util.Objects::nonNull)
                .mapToInt(java.math.BigInteger::intValue).max().orElse(0) + 1);
        Formato chico = new Formato(false, false, false, null, 18);
        CTFootnotes nueva = (CTFootnotes) XmlUtils.unwrap(XmlUtils.unmarshalString("<w:footnotes " + Ooxml.XMLNS + ">"
                + "<w:footnote w:id=\"" + id + "\">"
                + p("<w:r><w:rPr><w:vertAlign w:val=\"superscript\"/><w:sz w:val=\"18\"/><w:szCs w:val=\"18\"/></w:rPr><w:footnoteRef/></w:r>"
                + r(" " + texto, chico), new Parrafo(0, 0, "both", false))
                + "</w:footnote></w:footnotes>"));
        notas.getFootnote().add(nueva.getFootnote().getFirst());
        return id;
    }

    private static int anchoUtil(WordprocessingMLPackage pkg) {
        try {
            List<SectionWrapper> secciones = pkg.getDocumentModel().getSections();
            int w = secciones.getLast().getPageDimensions().getWritableWidthTwips();
            return w > 2000 ? w : ANCHO_PROTOTIPO;
        } catch (RuntimeException e) {
            return ANCHO_PROTOTIPO;
        }
    }

    private static List<Object> desdeXml(String cuerpo) throws JAXBException {
        Document doc = (Document) XmlUtils.unmarshalString(
                "<w:document " + Ooxml.XMLNS + "><w:body>" + cuerpo + "</w:body></w:document>");
        return new ArrayList<>(doc.getBody().getContent());
    }

    // ---------- marcadores

    /** Un párrafo y la lista que lo contiene, para poder quitarlo o reemplazarlo. */
    private record Lugar(P p, List<Object> lista, Object elemento, boolean superior) {
    }

    private static WordprocessingMLPackage cargar(byte[] docx) throws Docx4JException {
        return WordprocessingMLPackage.load(new ByteArrayInputStream(docx));
    }

    private static List<ContentAccessor> partesConTexto(WordprocessingMLPackage pkg) {
        List<ContentAccessor> res = new ArrayList<>();
        res.add(pkg.getMainDocumentPart());
        for (Part parte : pkg.getParts().getParts().values()) {
            if (parte instanceof HeaderPart || parte instanceof FooterPart) {
                res.add((ContentAccessor) parte);
            }
        }
        return res;
    }

    private static Lugar buscarCuerpo(MainDocumentPart principal) {
        List<Lugar> lugares = new ArrayList<>();
        recorrer(principal.getContent(), lugares, true);
        return lugares.stream()
                .filter(l -> texto(l.p()).strip().equals("${" + CUERPO + "}"))
                .findFirst().orElse(null);
    }

    private static void recorrer(List<Object> lista, List<Lugar> res, boolean superior) {
        for (Object o : lista) {
            Object u = XmlUtils.unwrap(o);
            if (u instanceof P p) {
                res.add(new Lugar(p, lista, o, superior));
            } else {
                List<Object> hijos = TraversalUtil.getChildrenImpl(u);
                if (hijos != null) {
                    recorrer(hijos, res, false);
                }
            }
        }
    }

    /**
     * Reemplaza los marcadores de cada párrafo. Word suele partir un marcador en varios trozos de
     * texto al editarlo: se trabaja sobre el texto unido y se reparte el resultado sin tocar los
     * trozos que no forman parte del marcador (logo, tabulaciones, campos).
     */
    private static void reemplazar(List<Object> contenido, Map<String, String> valores, P cuerpo, Set<String> usados) {
        List<Lugar> lugares = new ArrayList<>();
        recorrer(contenido, lugares, true);
        for (Lugar l : lugares) {
            if (l.p() == cuerpo) {
                continue;
            }
            List<Text> trozos = new ArrayList<>();
            boolean[] complejo = {false};
            textos(l.p(), trozos, complejo);
            StringBuilder unido = new StringBuilder();
            trozos.forEach(t -> unido.append(nn(t.getValue())));
            Matcher m = MARCADOR.matcher(unido);
            List<int[]> hallados = new ArrayList<>();
            while (m.find()) {
                if (valores.containsKey(m.group(1))) {
                    hallados.add(new int[]{m.start(), m.end()});
                    usados.add(m.group(1));
                }
            }
            if (hallados.isEmpty()) {
                continue;
            }
            int[] inicios = new int[trozos.size()];
            for (int i = 1; i < trozos.size(); i++) {
                inicios[i] = inicios[i - 1] + nn(trozos.get(i - 1).getValue()).length();
            }
            // Del último al primero: así las posiciones de los anteriores no cambian
            for (int k = hallados.size() - 1; k >= 0; k--) {
                int ini = hallados.get(k)[0];
                int fin = hallados.get(k)[1];
                String nombre = unido.substring(ini + 2, fin - 1);
                int a = trozo(inicios, ini);
                int z = trozo(inicios, fin - 1);
                Text ta = trozos.get(a);
                Text tz = trozos.get(z);
                String va = nn(ta.getValue());
                String vz = nn(tz.getValue());
                String despues = vz.substring(fin - inicios[z]);
                if (a == z) {
                    ta.setValue(va.substring(0, ini - inicios[a]) + valores.get(nombre) + despues);
                } else {
                    ta.setValue(va.substring(0, ini - inicios[a]) + valores.get(nombre));
                    for (int i = a + 1; i < z; i++) {
                        trozos.get(i).setValue("");
                    }
                    tz.setValue(despues);
                }
                ta.setSpace("preserve");
                tz.setSpace("preserve");
            }
            // Un párrafo que solo tenía marcadores vacíos (la marca de borrador ya validada) sobra
            if (l.superior() && !complejo[0] && texto(l.p()).isBlank() && l.lista().size() > 1) {
                l.lista().remove(l.elemento());
            }
        }
    }

    private static int trozo(int[] inicios, int pos) {
        int i = inicios.length - 1;
        while (i > 0 && inicios[i] > pos) {
            i--;
        }
        return i;
    }

    /** Los w:t del párrafo en orden; complejo: tiene imagen o campo, no se debe borrar. */
    private static void textos(Object o, List<Text> res, boolean[] complejo) {
        List<Object> hijos = TraversalUtil.getChildrenImpl(o);
        if (hijos == null) {
            return;
        }
        for (Object h : hijos) {
            if (h instanceof JAXBElement<?> je && je.getValue() instanceof Text t) {
                // w:t sí; w:instrText y w:delText no son texto visible
                if ("t".equals(je.getName().getLocalPart())) {
                    res.add(t);
                }
                continue;
            }
            Object u = XmlUtils.unwrap(h);
            if (u instanceof Drawing || u instanceof Pict || u instanceof FldChar) {
                complejo[0] = true;
            }
            textos(u, res, complejo);
        }
    }

    private static String texto(P p) {
        List<Text> l = new ArrayList<>();
        textos(p, l, new boolean[1]);
        StringBuilder b = new StringBuilder();
        l.forEach(t -> b.append(nn(t.getValue())));
        return b.toString();
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }
}
