package pe.gob.pj.csjpuno.sira.config;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Carpetas locales de trabajo. Se crean al iniciar y siempre con ruta absoluta. */
@Component
public class DirectoriosTrabajo {

    private final Path entrantes;
    private final Path audio;
    private final Path temporal;
    private final Path multipart;

    public DirectoriosTrabajo(AppProperties props) {
        Path base = props.trabajoDir().toAbsolutePath().normalize();
        this.entrantes = crear(base.resolve("entrantes"));
        this.audio = crear(base.resolve("audio"));
        this.temporal = crear(base.resolve("tmp"));
        this.multipart = crear(base.resolve("multipart"));
    }

    private static Path crear(Path p) {
        try {
            return Files.createDirectories(p);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta " + p, e);
        }
    }

    public Path entrantes() { return entrantes; }
    public Path audio() { return audio; }
    public Path temporal() { return temporal; }
    public Path multipart() { return multipart; }
}
