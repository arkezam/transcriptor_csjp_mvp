package pe.csjp.transcriptor.integration.almacen;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.apache.sshd.sftp.client.SftpClient;
import org.springframework.integration.file.remote.session.Session;
import org.springframework.integration.sftp.session.SftpRemoteFileTemplate;

/** Almacén SFTP sobre Spring Integration. */
public class AlmacenSftp implements AlmacenArchivos {

    private final SftpRemoteFileTemplate plantilla;
    private final String raiz;

    public AlmacenSftp(SftpRemoteFileTemplate plantilla, String raiz) {
        this.plantilla = plantilla;
        String r = raiz == null ? "" : raiz.trim();
        this.raiz = r.endsWith("/") ? r.substring(0, r.length() - 1) : r;
    }

    @Override
    public String guardar(Path local, String ruta) {
        String destino = completa(ruta);
        String tmp = destino + ".part";
        plantilla.execute((Session<SftpClient.DirEntry> s) -> {
            int barra = destino.lastIndexOf('/');
            crearCarpetas(s, barra < 0 ? "" : destino.substring(0, barra));
            try (InputStream in = Files.newInputStream(local)) {
                s.write(in, tmp);
            }
            if (s.exists(destino)) {
                s.remove(destino);
            }
            s.rename(tmp, destino);
            return null;
        });
        return ruta;
    }

    @Override
    public void leer(String ruta, OutputStream destino) {
        plantilla.execute((Session<SftpClient.DirEntry> s) -> {
            s.read(completa(ruta), destino);
            return null;
        });
    }

    @Override
    public void eliminar(String ruta) {
        plantilla.execute((Session<SftpClient.DirEntry> s) -> s.remove(completa(ruta)));
    }

    @Override
    public Optional<Path> archivoLocal(String ruta) {
        return Optional.empty();
    }

    private String completa(String ruta) {
        Rutas.validar(ruta);
        return raiz.isEmpty() ? ruta : raiz + "/" + ruta;
    }

    /** SFTP crea una carpeta por llamada: se recorre la ruta nivel por nivel. */
    private static void crearCarpetas(Session<?> s, String carpeta) throws IOException {
        if (carpeta.isEmpty()) {
            return;
        }
        StringBuilder actual = new StringBuilder(carpeta.startsWith("/") ? "/" : "");
        for (String parte : carpeta.split("/")) {
            if (parte.isEmpty()) {
                continue;
            }
            if (!actual.isEmpty() && actual.charAt(actual.length() - 1) != '/') {
                actual.append('/');
            }
            actual.append(parte);
            if (!s.exists(actual.toString())) {
                s.mkdir(actual.toString());
            }
        }
    }
}
