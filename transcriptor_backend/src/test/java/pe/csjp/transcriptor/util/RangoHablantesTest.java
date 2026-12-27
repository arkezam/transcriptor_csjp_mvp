package pe.csjp.transcriptor.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.enums.CargoColegiado;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;

class RangoHablantesTest {

    private static Audiencia vistaTipica() {
        Audiencia a = new Audiencia();
        for (int i = 0; i < 3; i++) {
            a.getColegiado().add(new MiembroColegiado("Juez " + i, CargoColegiado.porPosicion(i), i == 1));
        }
        Expediente e = new Expediente();
        e.reemplazarPartes(List.of(parte(LadoProcesal.DEMANDANTE), parte(LadoProcesal.DEMANDADO)));
        a.setExpediente(e);
        a.reemplazarAbogados(List.of(abogado(LadoProcesal.DEMANDANTE), abogado(LadoProcesal.DEMANDADO)));
        return a;
    }

    private static ParteProcesal parte(LadoProcesal lado) {
        ParteProcesal p = new ParteProcesal();
        p.setLado(lado);
        p.setNombre("Parte");
        return p;
    }

    private static AbogadoAudiencia abogado(LadoProcesal lado) {
        AbogadoAudiencia x = new AbogadoAudiencia();
        x.setLado(lado);
        x.setNombre("Abogado");
        return x;
    }

    @Test
    void sinAsistenciaMarcadaDejaMargenParaLasPartes() {
        // 3 jueces + relator y secretaría + voz extra + 2 abogados + 1 por cada parte sin marcar
        assertThat(RangoHablantes.de(vistaTipica())).isEqualTo(new RangoHablantes(3, 10));
    }

    @Test
    void partesAusentesNoCuentan() {
        Audiencia a = vistaTipica();
        Asistencia asis = new Asistencia();
        asis.setAbogadoDemandante(true);
        asis.setAbogadoDemandado(true);
        asis.setDemandante(false);
        asis.setDemandado(false);
        a.setAsistencia(asis);

        assertThat(RangoHablantes.de(a)).isEqualTo(new RangoHablantes(3, 8));
    }

    @Test
    void colegiadoVacioSuponeTresJueces() {
        Audiencia a = vistaTipica();
        a.getColegiado().clear();
        assertThat(RangoHablantes.de(a).maximo()).isEqualTo(10);
    }
}
