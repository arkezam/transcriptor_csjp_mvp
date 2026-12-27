package pe.csjp.transcriptor.service.reglas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;

class SugeridorRolesTest {

    @Test
    void proponeLosRolesPorLoQueDiceCadaVoz() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        p.voces.forEach(v -> {
            v.setRol(null);
            v.setIndiceJuez(null);
        });

        new SugeridorRoles().sugerir(p.audiencia, p.voces, p.intervenciones);

        assertSugerido(p.relator, RolInterviniente.RELATOR, null);
        assertSugerido(p.presidente, RolInterviniente.JUEZ, 0);
        assertSugerido(p.director, RolInterviniente.JUEZ, 1);
        assertSugerido(p.juez, RolInterviniente.JUEZ, 2);
        assertSugerido(p.abogadoDte, RolInterviniente.ABOGADO_DEMANDANTE, null);
        assertSugerido(p.abogadoDdo, RolInterviniente.ABOGADO_DEMANDADO, null);
        assertThat(p.abogadoDte.getMotivoSugerencia()).isEqualTo("menciona su nombre al acreditarse");
        assertThat(p.voces).noneMatch(VozAudiencia::isConfirmada);
    }

    private static void assertSugerido(VozAudiencia v, RolInterviniente rol, Integer indice) {
        assertThat(v.getRolSugerido()).as(v.getEtiqueta()).isEqualTo(rol);
        assertThat(v.getIndiceJuezSugerido()).as(v.getEtiqueta()).isEqualTo(indice);
        assertThat(v.getRol()).isEqualTo(rol);
    }
}
