package pe.csjp.transcriptor.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

/** Carpetas locales de trabajo. Se crean al iniciar y siempre con ruta absoluta. */
@Component
public class DirectoriosTrabajo {

    private final Path entrantes;
    private final Path audio;
    private final Path temporal;
    private final Path multipart;
    private final Path cache;
    private final Path libreoffice;

    public DirectoriosTrabajo(AppProperties props) {
        Path base = props.trabajoDir().toAbsolutePath().normalize();
        this.entrantes = crear(base.resolve("entrantes"));
        this.audio = crear(base.resolve("audio"));
        this.temporal = crear(base.resolve("tmp"));
        this.multipart = crear(base.resolve("multipart"));
        this.cache = crear(base.resolve("cache"));
        this.libreoffice = crear(base.resolve("libreoffice"));
    }

    private static Path crear(Path p) {
        try {
            return Files.createDirectories(p);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta " + p, e);
        }
    }

    /** Videos recibidos que esperan conversión. */
    public Path entrantes() { return entrantes; }

    /** Audio recién convertido, antes de subirlo al almacén. */
    public Path audio() { return audio; }

    public Path temporal() { return temporal; }

    public Path multipart() { return multipart; }

    /** Copias de audios del SFTP para escucharlos en el portal. */
    public Path cache() { return cache; }

    /** Perfil propio de LibreOffice para convertir a PDF sin chocar con una sesión abierta. */
    public Path libreoffice() { return libreoffice; }
}
