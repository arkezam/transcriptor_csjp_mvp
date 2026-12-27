package pe.csjp.transcriptor.dto.acta;

import org.springframework.http.MediaType;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;

import java.util.Locale;

public enum FormatoActa {
    DOCX("docx", MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")),
    PDF("pdf", MediaType.APPLICATION_PDF);

    private final String extension;
    private final MediaType tipo;

    FormatoActa(String extension, MediaType tipo) {
        this.extension = extension;
        this.tipo = tipo;
    }

    public String extension() {
        return extension;
    }

    public MediaType tipo() {
        return tipo;
    }

    public static FormatoActa de(String s) {
        try {
            return valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new SolicitudInvalidaException("Formato no válido: " + s + ". Usa docx o pdf.");
        }
    }
}
