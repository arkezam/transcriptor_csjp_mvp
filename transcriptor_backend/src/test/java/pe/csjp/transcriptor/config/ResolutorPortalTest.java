package pe.csjp.transcriptor.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

class ResolutorPortalTest {

    @TempDir
    Path dir;

    private Resource resolver(String ruta) throws Exception {
        Files.writeString(dir.resolve("index.html"), "<app-root></app-root>");
        Files.writeString(dir.resolve("main-ABC123.js"), "console.log(1)");
        return new WebConfig.ResolutorPortal().getResource(ruta, new FileSystemResource(dir.toString() + "/"));
    }

    @Test
    void sirve_los_archivos_del_portal() throws Exception {
        assertThat(resolver("main-ABC123.js").getFilename()).isEqualTo("main-ABC123.js");
    }

    @Test
    void las_rutas_de_angular_reciben_index_html() throws Exception {
        assertThat(resolver("").getFilename()).isEqualTo("index.html");
        assertThat(resolver("bandeja").getFilename()).isEqualTo("index.html");
        assertThat(resolver("audiencias/7/revision").getFilename()).isEqualTo("index.html");
    }

    @Test
    void la_api_y_los_archivos_que_faltan_son_404() throws Exception {
        assertThat(resolver("api/no-existe")).isNull();
        assertThat(resolver("actuator/otra")).isNull();
        assertThat(resolver("main-VIEJO.js")).isNull();
        assertThat(resolver("../secreto.txt")).isNull();
    }
}
