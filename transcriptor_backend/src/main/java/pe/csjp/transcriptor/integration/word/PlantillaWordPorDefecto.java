package pe.csjp.transcriptor.integration.word;

import jakarta.xml.bind.JAXBException;
import org.docx4j.XmlUtils;
import org.docx4j.model.structure.PageSizePaper;
import org.docx4j.openpackaging.exceptions.Docx4JException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart;
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.relationships.Relationship;
import org.docx4j.wml.Document;
import org.docx4j.wml.Ftr;
import org.docx4j.wml.Hdr;
import org.docx4j.wml.Styles;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.integration.word.Ooxml.Formato;
import pe.csjp.transcriptor.integration.word.Ooxml.Parrafo;

import java.io.ByteArrayOutputStream;

import static pe.csjp.transcriptor.integration.word.Ooxml.XMLNS;
import static pe.csjp.transcriptor.integration.word.Ooxml.campo;
import static pe.csjp.transcriptor.integration.word.Ooxml.p;
import static pe.csjp.transcriptor.integration.word.Ooxml.r;

/**
 * Plantilla inicial: A4, Arial 11, membrete con la corte, la sala, el expediente y el juzgado de origen,
 * y «Página X de Y» al pie, como las actas de la Sala Laboral de Puno. Relatoría la descarga, la ajusta en Word y la vuelve a subir.
 */
@Component
public class PlantillaWordPorDefecto {

    private static final String ESTILOS = "<w:styles " + XMLNS + "><w:docDefaults><w:rPrDefault><w:rPr>"
            + "<w:rFonts w:ascii=\"Arial\" w:hAnsi=\"Arial\" w:cs=\"Arial\" w:eastAsia=\"Arial\"/>"
            + "<w:sz w:val=\"22\"/><w:szCs w:val=\"22\"/><w:lang w:val=\"es-PE\"/></w:rPr></w:rPrDefault></w:docDefaults>"
            + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>"
            + "<w:style w:type=\"table\" w:default=\"1\" w:styleId=\"TablaNormal\"><w:name w:val=\"Normal Table\"/>"
            + "<w:tblPr><w:tblInd w:w=\"0\" w:type=\"dxa\"/><w:tblCellMar><w:top w:w=\"0\" w:type=\"dxa\"/>"
            + "<w:left w:w=\"108\" w:type=\"dxa\"/><w:bottom w:w=\"0\" w:type=\"dxa\"/><w:right w:w=\"108\" w:type=\"dxa\"/>"
            + "</w:tblCellMar></w:tblPr></w:style></w:styles>";

    /**
     * Como en las actas de la Sala: a la izquierda la corte; a la derecha «SALA LABORAL DE PUNO»,
     * «EXP: …» y «PROCEDE: …». Tabla sin bordes de dos columnas (ancho útil de A4 con estos márgenes).
     */
    private static String membrete() {
        String caps = "<w:rPr><w:b/><w:caps/><w:sz w:val=\"18\"/><w:szCs w:val=\"18\"/></w:rPr>";
        String normal = "<w:rPr><w:sz w:val=\"18\"/><w:szCs w:val=\"18\"/></w:rPr>";
        String pr = "<w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/></w:pPr>";
        String sinBordes = "<w:tblBorders><w:top w:val=\"nil\"/><w:left w:val=\"nil\"/><w:bottom w:val=\"nil\"/>"
                + "<w:right w:val=\"nil\"/><w:insideH w:val=\"nil\"/><w:insideV w:val=\"nil\"/></w:tblBorders>";
        return "<w:tbl><w:tblPr><w:tblW w:w=\"9070\" w:type=\"dxa\"/>" + sinBordes + "<w:tblLayout w:type=\"fixed\"/></w:tblPr>"
                + "<w:tblGrid><w:gridCol w:w=\"2400\"/><w:gridCol w:w=\"6670\"/></w:tblGrid><w:tr>"
                + "<w:tc><w:tcPr><w:tcW w:w=\"2400\" w:type=\"dxa\"/></w:tcPr>"
                + "<w:p>" + pr + "<w:r>" + caps + "<w:t xml:space=\"preserve\">${CORTE}</w:t></w:r></w:p></w:tc>"
                + "<w:tc><w:tcPr><w:tcW w:w=\"6670\" w:type=\"dxa\"/></w:tcPr>"
                + "<w:p>" + pr + "<w:r>" + caps + "<w:t xml:space=\"preserve\">${SALA} de ${SEDE}</w:t></w:r></w:p>"
                + "<w:p>" + pr + "<w:r>" + normal + "<w:t xml:space=\"preserve\">EXP: ${EXPEDIENTE}</w:t></w:r></w:p>"
                + "<w:p>" + pr + "<w:r>" + normal + "<w:t xml:space=\"preserve\">PROCEDE: ${PROCEDENCIA}</w:t></w:r></w:p>"
                + "</w:tc></w:tr></w:tbl>";
    }

    public byte[] crear() {
        try {
            WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage(PageSizePaper.A4, false);
            MainDocumentPart principal = pkg.getMainDocumentPart();
            principal.getStyleDefinitionsPart().setJaxbElement((Styles) XmlUtils.unmarshalString(ESTILOS));

            Formato chico = new Formato(false, false, false, null, 18);
            HeaderPart encabezado = new HeaderPart();
            encabezado.setJaxbElement((Hdr) XmlUtils.unmarshalString("<w:hdr " + XMLNS + ">"
                    + p(r("${" + GeneradorWord.MARCA_BORRADOR + "}", new Formato(true, false, false, "B00020", 16)),
                    new Parrafo(0, 60, "center", false))
                    + membrete()
                    + p("", new Parrafo(0, 120, "left", false))
                    + "</w:hdr>"));
            Relationship relEncabezado = principal.addTargetPart(encabezado);

            FooterPart pie = new FooterPart();
            pie.setJaxbElement((Ftr) XmlUtils.unmarshalString("<w:ftr " + XMLNS + ">"
                    + p(r("Página ", chico) + campo("PAGE", chico) + r(" de ", chico) + campo("NUMPAGES", chico),
                    new Parrafo(0, 0, "right", false))
                    + "</w:ftr>"));
            Relationship relPie = principal.addTargetPart(pie);

            principal.setJaxbElement((Document) XmlUtils.unmarshalString("<w:document " + XMLNS + "><w:body>"
                    + p(r("${" + GeneradorWord.CUERPO + "}", Formato.NORMAL), Parrafo.NORMAL)
                    + "<w:sectPr><w:headerReference w:type=\"default\" r:id=\"" + relEncabezado.getId() + "\"/>"
                    + "<w:footerReference w:type=\"default\" r:id=\"" + relPie.getId() + "\"/>"
                    + "<w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                    + "<w:pgMar w:top=\"1700\" w:right=\"1418\" w:bottom=\"1300\" w:left=\"1418\" w:header=\"700\" w:footer=\"600\" w:gutter=\"0\"/>"
                    + "</w:sectPr></w:body></w:document>"));

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pkg.save(out);
            return out.toByteArray();
        } catch (Docx4JException | JAXBException e) {
            throw new ProcesamientoException("No se pudo crear la plantilla por defecto: " + e.getMessage(), e, false);
        }
    }
}
