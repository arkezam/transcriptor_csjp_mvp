package pe.csjp.transcriptor.service.reglas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Nivel;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.TipoActo;

class ControlActaTest {

    private final ControlActa control = new ControlActa(new RedactorFormulas(), new VerificadorFuente(),
            PropiedadesDePrueba.crear());

    @Test
    void sinClasificarSoloControlaDatosYVoces() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        assertThat(alertas(p, Set.of())).isEmpty();

        p.juez.setConfirmada(false);
        List<AlertaResponse> r = alertas(p, Set.of());
        assertThat(r).extracting(AlertaResponse::clave).containsExactly("voces");
        assertThat(r.getFirst().destino().vozId()).isEqualTo(p.juez.getId());
    }

    @Test
    void clasificadaPideRedaccionesConfirmacionesYHoras() {
        AudienciaDePrueba p = clasificada();
        Intervencion informe = acto(p, TipoActo.INFORME_APELACION);
        Intervencion argumento = acto(p, TipoActo.ARGUMENTO);
        Intervencion diferir = acto(p, TipoActo.DIFERIR_FALLO);

        List<AlertaResponse> r = alertas(p, Set.of());

        assertThat(r).allMatch(x -> x.nivel() == Nivel.BLOQUEA);
        assertThat(r).extracting(AlertaResponse::clave).contains(
                "rd" + informe.getId(), "rd" + argumento.getId(), "cf" + diferir.getId(), "hi", "hf", "estrado");
        assertThat(r).hasSize(8);
    }

    @Test
    void avisaDatosQueNoEstanEnLaFuenteYCitasInventadas() {
        AudienciaDePrueba p = clasificada();
        p.audiencia.setHoraInicio(LocalTime.of(9, 5));
        p.audiencia.setHoraFin(LocalTime.of(9, 40));
        Intervencion argumento = acto(p, TipoActo.ARGUMENTO);
        argumento.setTextoActa("Sostiene que la sentencia no valoró boletas por 4000 soles.");
        argumento.setOrigenTexto(OrigenTexto.IA);
        argumento.setCitas(List.of("no valoró las boletas de pago", "pagamos todo el año"));

        List<AlertaResponse> r = alertas(p, Set.of());
        AlertaResponse dato = r.stream().filter(x -> x.clave().startsWith("vf" + argumento.getId())).findFirst().orElseThrow();
        assertThat(dato.nivel()).isEqualTo(Nivel.REVISAR);
        assertThat(dato.detalle()).endsWith(": 4000");
        assertThat(r).extracting(AlertaResponse::clave).contains("ct" + argumento.getId());

        // Marcada como revisada: sigue en la lista, al final
        List<AlertaResponse> conRevisada = alertas(p, Set.of(dato.clave()));
        assertThat(conRevisada.getLast().clave()).isEqualTo(dato.clave());
        assertThat(conRevisada.getLast().revisada()).isTrue();
    }

    private static AudienciaDePrueba clasificada() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        new ClasificadorActos().clasificar(p.audiencia, p.intervenciones);
        p.ponerIds();
        p.audiencia.setClasificadaEn(Instant.now());
        return p;
    }

    private static Intervencion acto(AudienciaDePrueba p, TipoActo acto) {
        return p.intervenciones.stream().filter(i -> i.getActo() == acto).findFirst().orElseThrow();
    }

    private List<AlertaResponse> alertas(AudienciaDePrueba p, Set<String> revisadas) {
        return control.alertas(p.audiencia, null, p.voces, p.intervenciones, revisadas);
    }
}
