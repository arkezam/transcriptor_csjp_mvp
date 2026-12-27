package pe.csjp.transcriptor.integration.word;

import org.docx4j.XmlUtils;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.wml.Document;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.dto.acta.ActaDocumento;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Dato;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Fila;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Seccion;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Trozo;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneradorWordTest {

    private final GeneradorWord generador = new GeneradorWord();
    private final byte[] plantilla = new PlantillaWordPorDefecto().crear();

    @Test
    void borradorLlevaLaMarcaYLosDatos() throws Exception {
        generador.verificarPlantilla(plantilla);
        String[] partes = textos(generador.generar(acta(true), plantilla));
        String cuerpo = partes[0];
        String encabezado = partes[1];

        assertThat(encabezado).contains(GeneradorWord.TEXTO_BORRADOR)
                .contains("Corte Superior de Justicia de Puno")
                .contains("Sala Laboral de Puno")
                .contains("EXP: 00123-2024-0-2101-JR-LA-01")
                .contains("PROCEDE: Juzgado de Trabajo - Sede Puno");
        assertThat(cuerpo).contains("ACTA DE REGISTRO DE AUDIENCIA PÚBLICA DE VISTA DE LA CAUSA")
                .contains("DEMANDANTE : ________")
                .contains("VERIFICACIÓN DE LA PRESENCIA DE AMBAS PARTES DEL PROCESO E INCIDENCIAS")
                .contains("PARTE DEMANDANTE")
                .contains("Colegiatura : ________")
                .contains("00:10 Relator de la Sala: [PENDIENTE DE REDACTAR]")
                .contains("05:00 Abogado(a) de la parte demandante: Sustenta su apelación &amp; pide que se revoque.")
                .contains("De lo que doy fe.");
        assertThat(cuerpo + encabezado).doesNotContain("${");
        // La nota al pie es una nota de Word, llamada junto a «Jueces Superiores»
        assertThat(partes[3]).contains("Nota de licencia.");
        assertThat(partes[4]).containsPattern("Jueces Superiores</w:t></w:r><w:r>(<w:rPr>.*?</w:rPr>)?<w:footnoteReference w:id=\"1\"/>");
        // Cada párrafo del acta termina con guiones hasta el margen
        assertThat(partes[4]).contains("w:leader=\"hyphen\"");
    }

    @Test
    void validadaNoLlevaMarcaNiDejaElParrafoVacio() throws Exception {
        String[] partes = textos(generador.generar(acta(false), plantilla));
        assertThat(partes[1]).doesNotContain("BORRADOR").contains("EXP: 00123");
        // El encabezado: la marca (se quita), el membrete (1 + 3 párrafos) y un párrafo de separación
        assertThat(partes[2]).isEqualTo("5");
    }

    @Test
    void reemplazaMarcadoresPartidosEnVariosTrozos() throws Exception {
        String ns = Ooxml.XMLNS;
        WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage();
        pkg.getMainDocumentPart().setJaxbElement((Document) XmlUtils.unmarshalString("<w:document " + ns + "><w:body>"
                + "<w:p><w:r><w:t xml:space=\"preserve\">Exp. ${EXPE</w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>DIEN</w:t></w:r>"
                + "<w:r><w:t xml:space=\"preserve\">TE} de ${SEDE}, ${NO_EXISTE}.</w:t></w:r></w:p>"
                + "<w:p><w:r><w:t>${CUER</w:t></w:r><w:r><w:t>PO}</w:t></w:r></w:p>"
                + "</w:body></w:document>"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        pkg.save(out);

        String cuerpo = textos(generador.generar(acta(false), out.toByteArray()))[0];

        assertThat(cuerpo).contains("Exp. 00123-2024-0-2101-JR-LA-01 de Puno, ${NO_EXISTE}.")
                .contains("ACTA DE REGISTRO").doesNotContain("${CUERPO}");
    }

    @Test
    void rechazaPlantillasInservibles() throws Exception {
        assertThatThrownBy(() -> generador.verificarPlantilla("no es un docx".getBytes()))
                .isInstanceOf(SolicitudInvalidaException.class);

        WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage();
        pkg.getMainDocumentPart().addParagraphOfText("Sin marcador de cuerpo");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        pkg.save(out);
        assertThatThrownBy(() -> generador.verificarPlantilla(out.toByteArray()))
                .isInstanceOf(SolicitudInvalidaException.class).hasMessageContaining("${CUERPO}");
    }

    // ---------- auxiliares

    private static ActaDocumento acta(boolean borrador) {
        return new ActaDocumento(borrador, "00123-2024-0-2101-JR-LA-01", "Sala Laboral", "Puno",
                "Corte Superior de Justicia de Puno", "lunes quince de diciembre del año dos mil veinticinco",
                List.of("ACTA DE REGISTRO DE AUDIENCIA PÚBLICA DE VISTA DE LA CAUSA"),
                List.of(new Dato("EXPEDIENTE", "00123-2024-0-2101-JR-LA-01"), new Dato("DEMANDANTE", null),
                        new Dato("PROCEDENCIA", "Juzgado de Trabajo - Sede Puno")),
                List.of(Trozo.fijo("En la ciudad de Puno, siendo "), Trozo.manual(null),
                        Trozo.fijo(" los señores Jueces Superiores"), Trozo.nota(), Trozo.fijo(":")),
                List.of(List.of(Trozo.expediente("Juez Uno", false), Trozo.fijo(" (presidente).")) ),
                List.of(List.of(Trozo.fijo("Se deja constancia."))),
                List.of(new Seccion("VERIFICACIÓN DE LA PRESENCIA DE AMBAS PARTES DEL PROCESO E INCIDENCIAS", List.of(
                                Fila.parte("PARTE DEMANDANTE", List.of(new Dato("Abogado(a)", "Ana"), new Dato("Colegiatura", null))),
                                Fila.intervencion(1L, "00:10", "Relator de la Sala", List.of(), null))),
                        new Seccion("EXPOSICIÓN ORAL DE LOS ABOGADOS ASISTENTES", List.of(
                                Fila.intervencion(2L, "05:00", "Abogado(a) de la parte demandante",
                                        List.of("Sustenta su apelación & pide que se revoque."), OrigenTexto.IA)))),
                List.of(Trozo.fijo("Con lo que se dio por concluida. "), Trozo.fijo("De lo que doy fe.")),
                "Nota de licencia.");
    }

    /** [document.xml, header1.xml, número de párrafos del encabezado, footnotes.xml] sin etiquetas, y document.xml tal cual. */
    private static String[] textos(byte[] docx) throws Exception {
        String doc = "";
        String hdr = "";
        String notas = "";
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String xml = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                if (e.getName().equals("word/document.xml")) doc = xml;
                else if (e.getName().startsWith("word/header")) hdr = xml;
                else if (e.getName().equals("word/footnotes.xml")) notas = xml;
            }
        }
        int parrafos = hdr.split("<w:p[ >]", -1).length - 1;
        return new String[]{plano(doc), plano(hdr), String.valueOf(parrafos), plano(notas), doc.replaceAll(">\\s+<", "><")};
    }

    private static String plano(String xml) {
        // docx4j guarda el XML con sangría: los espacios entre etiquetas no son texto
        return xml.replaceAll(">\\s+<", "><").replaceAll("<w:tab/>", " ").replaceAll("</w:p>", "\n").replaceAll("<[^>]+>", "");
    }
}
