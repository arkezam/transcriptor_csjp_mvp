package pe.csjp.transcriptor.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class WorkerSoloLocalFilterTest {

    private static AppProperties props(boolean soloLocal) {
        return new AppProperties(Path.of("datos"), null, null, null, null, null, null,
                new AppProperties.Worker(Duration.ofMinutes(10), 3, soloLocal), null, null, null, List.of(), null);
    }

    private static MockHttpServletResponse llamar(boolean soloLocal, String ruta, String desde) throws Exception {
        var req = new MockHttpServletRequest("POST", ruta);
        req.setRemoteAddr(desde);
        var res = new MockHttpServletResponse();
        var cadena = new MockFilterChain();
        new WorkerSoloLocalFilter(props(soloLocal)).doFilter(req, res, cadena);
        if (cadena.getRequest() != null) {
            res.setStatus(299); // marca: pasó al controlador
        }
        return res;
    }

    @Test
    void el_worker_del_mismo_equipo_pasa() throws Exception {
        assertThat(llamar(true, "/api/worker/trabajos/reclamar", "127.0.0.1").getStatus()).isEqualTo(299);
        assertThat(llamar(true, "/api/worker/trabajos/reclamar", "0:0:0:0:0:0:0:1").getStatus()).isEqualTo(299);
    }

    @Test
    void otro_equipo_de_la_red_recibe_403() throws Exception {
        assertThat(llamar(true, "/api/worker/trabajos/7/audio", "192.168.1.40").getStatus()).isEqualTo(403);
    }

    @Test
    void el_resto_de_la_api_y_el_modo_tunel_no_se_filtran() throws Exception {
        assertThat(llamar(true, "/api/audiencias", "192.168.1.40").getStatus()).isEqualTo(299);
        assertThat(llamar(false, "/api/worker/trabajos/reclamar", "10.50.0.2").getStatus()).isEqualTo(299);
    }
}
