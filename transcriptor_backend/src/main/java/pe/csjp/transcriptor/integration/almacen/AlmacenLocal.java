package pe.csjp.transcriptor.integration.almacen;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Para desarrollo, o cuando el almacenamiento es un disco montado en el servidor. */
public class AlmacenLocal implements AlmacenArchivos {

    private final Path raiz;

    public AlmacenLocal(Path raiz) {
        this.raiz = raiz.toAbsolutePath().normalize();
    }

    @Override
    public String guardar(Path local, String ruta) {
        Path destino = resolver(ruta);
        Path tmp = destino.resolveSibling(destino.getFileName() + ".part");
        try {
            Files.createDirectories(destino.getParent());
            Files.copy(local, tmp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return ruta;
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar " + ruta, e);
        }
    }

    @Override
    public void leer(String ruta, OutputStream destino) {
        try {
            Files.copy(resolver(ruta), destino);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + ruta, e);
        }
    }

    @Override
    public void eliminar(String ruta) {
        try {
            Files.deleteIfExists(resolver(ruta));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo eliminar " + ruta, e);
        }
    }

    @Override
    public Optional<Path> archivoLocal(String ruta) {
        return Optional.of(resolver(ruta));
    }

    private Path resolver(String ruta) {
        Path p = raiz.resolve(Rutas.validar(ruta)).normalize();
        if (!p.startsWith(raiz)) {
            throw new IllegalArgumentException("Ruta fuera del almacén: " + ruta);
        }
        return p;
    }
}
