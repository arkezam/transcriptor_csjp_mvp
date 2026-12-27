package pe.csjp.transcriptor.integration.almacen;

import java.io.OutputStream;
import java.nio.file.Path;
import java.util.Optional;

/** Destino de los audios: carpeta local o SFTP. Las rutas son relativas a la raíz. */
public interface AlmacenArchivos {

    /** Copia el archivo y devuelve la ruta relativa. Escribe en .part y renombra al final. */
    String guardar(Path local, String ruta);

    void leer(String ruta, OutputStream destino);

    void eliminar(String ruta);

    /** El archivo en disco local, si el almacén es local. Permite servirlo por rangos sin copiarlo. */
    Optional<Path> archivoLocal(String ruta);
}
