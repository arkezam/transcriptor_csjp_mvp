package pe.csjp.transcriptor.dto;

import java.nio.file.Path;

/** Audio listo para enviarse: el archivo local y lo que va en los encabezados. */
public record ArchivoAudio(Path archivo, String nombre, String tipoContenido, String sha256) {
}
