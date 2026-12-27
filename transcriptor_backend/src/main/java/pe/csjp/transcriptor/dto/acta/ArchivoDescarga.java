package pe.csjp.transcriptor.dto.acta;

import org.springframework.http.MediaType;

/** Archivo para entregar al navegador. */
public record ArchivoDescarga(String nombre, MediaType tipo, byte[] contenido) {
}
