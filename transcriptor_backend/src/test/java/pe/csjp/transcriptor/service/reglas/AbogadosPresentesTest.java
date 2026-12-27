package pe.csjp.transcriptor.service.reglas;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoActo;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AbogadosPresentesTest {

    private static Audiencia conAbogados(String... nombres) {
        Audiencia a = new Audiencia();
        List<AbogadoAudiencia> l = new ArrayList<>();
        for (int i = 0; i < nombres.length; i++) {
            AbogadoAudiencia x = new AbogadoAudiencia();
            x.setLado(LadoProcesal.DEMANDADO);
            x.setNombre(nombres[i]);
            x.setColegiatura(String.valueOf(1000 + i));
            x.setOrden(i);
            l.add(x);
        }
        a.reemplazarAbogados(l);
        return a;
    }

    private static List<Intervencion> acreditacion(String texto) {
        Intervencion i = new Intervencion();
        i.setActo(TipoActo.ACREDITACION_PARTE);
        i.setTextoLiteral(texto);
        return List.of(i);
    }

    @Test
    void reconoceAQuienSeAcreditoPorSuNombreOSuColegiatura() {
        Audiencia a = conAbogados("Guido Vivar Sedano", "Catalina Vásquez Huamanciza", "Zulema Vargas Villafuerte");

        var porNombre = AbogadosPresentes.de(a, LadoProcesal.DEMANDADO,
                acreditacion("Buenos días, abogada Catalina Vasquez, por la procuraduría."));
        assertThat(porNombre.dudoso()).isFalse();
        assertThat(porNombre.abogados()).extracting(AbogadoAudiencia::getNombre).containsExactly("Catalina Vásquez Huamanciza");

        var porColegiatura = AbogadosPresentes.de(a, LadoProcesal.DEMANDADO,
                acreditacion("Abogado con colegiatura 1002 y casilla electrónica 578."));
        assertThat(porColegiatura.abogados()).extracting(AbogadoAudiencia::getNombre).containsExactly("Zulema Vargas Villafuerte");
    }

    @Test
    void loMarcadoPorRelatoriaManda() {
        Audiencia a = conAbogados("Guido Vivar Sedano", "Catalina Vásquez Huamanciza", "Zulema Vargas Villafuerte");
        a.getAbogados().get(2).setAsistio(true);

        var s = AbogadosPresentes.de(a, LadoProcesal.DEMANDADO, acreditacion("Abogada Catalina Vasquez Huamanciza."));

        assertThat(s.abogados()).extracting(AbogadoAudiencia::getNombre).containsExactly("Zulema Vargas Villafuerte");
    }

    @Test
    void entreMuchosSinPistasVaElPrimeroYQuedaComoDudoso() {
        Audiencia a = conAbogados("Guido Vivar Sedano", "Catalina Vásquez Huamanciza", "Zulema Vargas Villafuerte");

        var s = AbogadosPresentes.de(a, LadoProcesal.DEMANDADO, acreditacion("Buenos días, por la demandada."));

        assertThat(s.dudoso()).isTrue();
        assertThat(s.abogados()).extracting(AbogadoAudiencia::getNombre).containsExactly("Guido Vivar Sedano");
        // Con uno o dos registrados se ponen todos, como antes
        assertThat(AbogadosPresentes.de(conAbogados("Ana Paz Soto", "Luis Rojas Paz"), LadoProcesal.DEMANDADO, List.of()).abogados())
                .hasSize(2);
    }
}
