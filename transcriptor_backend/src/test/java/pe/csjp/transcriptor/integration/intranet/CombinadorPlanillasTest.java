package pe.csjp.transcriptor.integration.intranet;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.AbogadoFinal;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.CausaCombinada;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.ParteFinal;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Abogado;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Causa;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Parte;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.TipoPlanilla;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Datos inventados. */
class CombinadorPlanillasTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 17);
    private static final String EXP = "00111-2025-0-2101-JR-LA-01";

    private static PlanillaLeida programacion() {
        Causa c = new Causa(DIA, 1, LocalTime.of(8, 30), EXP, "REPOSICION", "ORDINARIO", "1° JUZGADO DE TRABAJO - SEDE JULIACA",
                "RESOLUCION 5: 02/03/2026", List.of("RUIZ PAZ ANA", "SOTO VERA LUIS", "MAMANI CRUZ ROSA"),
                "RAMOS VILCA CARLOS", "FLORES HUANCA ANA",
                List.of(new Parte("PEREZ QUISPE ANA", "01234567", "JR. LIMA 123")),
                List.of(new Parte("MUNICIPALIDAD PROVINCIAL DE PUNO", "20123456789", null)),
                // La programación pega palabras y no separa a los demás abogados
                List.of(new Abogado(LadoProcesal.DEMANDANTE, TipoRepresentante.ABOGADO, "MAMANI LUQUE JUAN", "4321", "12345", "77"),
                        new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "RAMOSTITO LUIS", "9876", "999", null)),
                false, "Rosa Ccama Flores Pedro Apaza Choque", null, null, null);
        return new PlanillaLeida(TipoPlanilla.PROGRAMACION, "SALA LABORAL - SEDE ANEXA PUNO", List.of(DIA), List.of(), null, List.of(c));
    }

    private static PlanillaLeida agenda() {
        Causa c = new Causa(DIA, 1, LocalTime.of(8, 30), EXP, null, null, null, null, List.of(), null, null,
                List.of(new Parte("PEREZ QUISPE ANA", null, null)), List.of(new Parte("MUNICIPALIDAD PROVINCIAL DE PUNO", null, null)),
                List.of(new Abogado(LadoProcesal.DEMANDANTE, TipoRepresentante.ABOGADO, "MAMANI LUQUE JUAN", null, "12345", null),
                        new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.PROCURADOR, "RAMOS TITO LUIS", null, "999", null),
                        new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Rosa Ccama Flores", null, null, null)),
                true, null, true, true, null);
        return new PlanillaLeida(TipoPlanilla.AGENDA, "SALA LABORAL - SEDE ANEXA PUNO", List.of(DIA), List.of(), null, List.of(c));
    }

    private static PlanillaLeida relacion() {
        Causa c = new Causa(DIA, 1, LocalTime.of(8, 30), EXP, null, null, null, null, List.of(), null, null,
                List.of(), List.of(), List.of(), false, null, null, null, true);
        return new PlanillaLeida(TipoPlanilla.RELACION, "SALA LABORAL - SEDE ANEXA PUNO", List.of(DIA),
                List.of("ANA RUIZ PAZ", "LUIS SOTO VERA", "ROSA MAMANI CRUZ"), "CARLOS RAMOS VILCA", List.of(c));
    }

    @Test
    void juntaLasTresPlanillasDeUnaCausa() {
        CombinadorPlanillas.Resultado r = CombinadorPlanillas.combinar(List.of(agenda(), relacion(), programacion()));

        assertThat(r.avisos()).isEmpty();
        assertThat(r.causas()).hasSize(1);
        CausaCombinada c = r.causas().getFirst();
        assertThat(c.fuentes()).containsExactlyInAnyOrder(TipoPlanilla.PROGRAMACION, TipoPlanilla.AGENDA, TipoPlanilla.RELACION);
        assertThat(c.materia()).isEqualTo("Reposición");
        assertThat(c.proceso()).isEqualTo("Ordinario laboral (Nueva Ley Procesal del Trabajo)");
        assertThat(c.procedencia()).isEqualTo("Primer Juzgado de Trabajo - Sede Juliaca");
        assertThat(c.resolucionApelada()).isEqualTo("Resolución 5 del 02/03/2026");
        assertThat(c.colegiado()).containsExactly("Ana Ruiz Paz", "Luis Soto Vera", "Rosa Mamani Cruz");
        assertThat(c.relator()).isEqualTo("Carlos Ramos Vilca");
        assertThat(c.secretario()).isEqualTo("Ana Flores Huanca");
        assertThat(c.demandantes()).containsExactly(new ParteFinal("Pérez Quispe Ana", "01234567", "JR. LIMA 123"));
        assertThat(c.demandados()).extracting(ParteFinal::nombre).containsExactly("Municipalidad Provincial de Puno");
        assertThat(c.apelante()).isEqualTo(Apelante.AMBOS);
        assertThat(c.informeOral()).isTrue();
        // Todos los de la agenda, con la colegiatura de la programación aunque esta pegue palabras
        assertThat(c.abogados()).containsExactly(
                new AbogadoFinal(LadoProcesal.DEMANDANTE, TipoRepresentante.ABOGADO, "Juan Mamani Luque", "4321", "12345", "77"),
                new AbogadoFinal(LadoProcesal.DEMANDADO, TipoRepresentante.PROCURADOR, "Luis Ramos Tito", "9876", "999", null),
                new AbogadoFinal(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Rosa Ccama Flores", null, null, null));
        assertThat(c.avisos()).isEmpty();
    }

    @Test
    void conSoloLaProgramacionAvisaQueFaltanAbogadosYQuienApela() {
        CombinadorPlanillas.Resultado r = CombinadorPlanillas.combinar(List.of(programacion()));

        assertThat(r.avisos()).singleElement().asString().contains("Sin la agenda");
        CausaCombinada c = r.causas().getFirst();
        assertThat(c.apelante()).isNull();
        assertThat(c.abogados()).extracting(AbogadoFinal::nombre).containsExactly("Juan Mamani Luque", "Luis Ramostito");
        assertThat(c.avisos()).singleElement().asString().contains("Rosa Ccama Flores");
    }

    @Test
    void sinLaProgramacionTomaElColegiadoDelDiaYAvisaLoQueFalta() {
        CombinadorPlanillas.Resultado r = CombinadorPlanillas.combinar(List.of(agenda(), relacion()));

        assertThat(r.avisos()).singleElement().asString().contains("Sin la programación");
        CausaCombinada c = r.causas().getFirst();
        assertThat(c.colegiado()).containsExactly("Ana Ruiz Paz", "Luis Soto Vera", "Rosa Mamani Cruz");
        assertThat(c.relator()).isEqualTo("Carlos Ramos Vilca");
        assertThat(c.materia()).isNull();
        assertThat(c.apelante()).isEqualTo(Apelante.AMBOS);
    }
}
