package pe.csjp.transcriptor.integration.intranet;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Abogado;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.Causa;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida.TipoPlanilla;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Datos inventados: las planillas reales tienen datos personales y no van al repositorio. */
class LectorPlanillasTest {

    @Test
    void leeLaAgendaConSusAbogadosCargosYApelante() throws Exception {
        byte[] pdf = new PdfDePrueba()
                .titulo("PODER JUDICIAL")
                .titulo("SALA LABORAL - SEDE ANEXA PUNO")
                .titulo("AGENDA JUEVES 17 DE DICIEMBRE DE 2026")
                .columnas(28, 50, 83, 110, 119, 81, 121, 112, 82)
                .fila(true, List.of("N°"), List.of("Hora"), List.of("N° Exp."), List.of("Demandante"), List.of("Abogado"),
                        List.of("Casilla"), List.of("Demandado(s)"), List.of("Abogado"), List.of("Casilla"))
                .fila(false, List.of("01"), List.of("08:30 a.m."), List.of("00111-2025-0-", "2101-JR-LA-01"),
                        List.of("PEREZ QUISPE ANA / ROJAS", "LUQUE PEDRO"),
                        List.of("---", "MAMANI LUQUE JUAN", "ABOGADO"),
                        List.of("Casilla electrónica:", "12345"),
                        List.of("MUNICIPALIDAD PROVINCIAL", "DE PUNO"),
                        List.of("APELANTE", "-RAMOS TITO LUIS", "PROCURADOR", "-Rosa Ccama Flores", "-Pedro Apaza", "Choque", "ABOGADOS"),
                        List.of("Casilla electrónica:", "999", "Casilla judicial:", "77"))
                .fila(false, List.of("02"), List.of("02:15 p.m."), List.of("00222-2024-0-", "2111-JR-LA-02"),
                        List.of("TITO MAMANI ROSA"), List.of("APELANTE", "COAQUIRA VILCA ELENA", "ABOGADA"),
                        List.of("Casilla electrónica:", "555"), List.of("EMPRESA DE PRUEBA S.A.C."),
                        List.of("---", "LUNA SOTO MARCO", "APODERADO"), List.of("Casilla electrónica:", "888"))
                .pdf();

        PlanillaLeida p = LectorPlanillas.leer(pdf);

        assertThat(p).isNotNull();
        assertThat(p.tipo()).isEqualTo(TipoPlanilla.AGENDA);
        assertThat(p.sala()).isEqualTo("SALA LABORAL - SEDE ANEXA PUNO");
        assertThat(p.fechas()).containsExactly(LocalDate.of(2026, 12, 17));
        assertThat(p.causas()).hasSize(2);

        Causa c = p.causas().getFirst();
        assertThat(c.orden()).isEqualTo(1);
        assertThat(c.hora()).isEqualTo(LocalTime.of(8, 30));
        assertThat(c.expediente()).isEqualTo("00111-2025-0-2101-JR-LA-01");
        assertThat(c.demandantes()).extracting(PlanillaLeida.Parte::nombre).containsExactly("PEREZ QUISPE ANA", "ROJAS LUQUE PEDRO");
        assertThat(c.demandados()).extracting(PlanillaLeida.Parte::nombre).containsExactly("MUNICIPALIDAD PROVINCIAL DE PUNO");
        assertThat(c.apelaDemandante()).isFalse();
        assertThat(c.apelaDemandado()).isTrue();
        assertThat(c.abogados()).containsExactly(
                new Abogado(LadoProcesal.DEMANDANTE, TipoRepresentante.ABOGADO, "MAMANI LUQUE JUAN", null, "12345", null),
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.PROCURADOR, "RAMOS TITO LUIS", null, "999", "77"),
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Rosa Ccama Flores", null, null, null),
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Pedro Apaza Choque", null, null, null));

        Causa d = p.causas().get(1);
        assertThat(d.hora()).isEqualTo(LocalTime.of(14, 15));
        assertThat(d.apelaDemandante()).isTrue();
        assertThat(d.apelaDemandado()).isFalse();
        assertThat(d.abogados()).extracting(Abogado::tipo).containsExactly(TipoRepresentante.ABOGADO, TipoRepresentante.APODERADO);
    }

    @Test
    void leeElCuadroConElInformeOralYElColegiadoEnOrdenNatural() throws Exception {
        byte[] pdf = new PdfDePrueba()
                .titulo("SALA LABORAL - SEDE ANEXA PUNO")
                .titulo("La Sala, presidida por Ana Ruiz Paz e integrada por Luis Soto Vera y Rosa Mamani Cruz,")
                .titulo("COMUNICA que realizará vistas EL DÍA LUNES 4 DE ENERO DE 2027")
                .titulo("CUADRO DE VISTAS DE LA CAUSA")
                .columnas(28, 93, 132, 149, 164, 44, 61, 104)
                .fila(true, List.of("n.°"), List.of("n.° Exp"), List.of("Demandante"), List.of("Demandado"), List.of("Materia"),
                        List.of("Inf. oral"), List.of("Hora"), List.of("Colegiado"))
                .fila(false, List.of("1"), List.of("00111-2025-0-2101-", "JR-LA-01"), List.of("PEREZ QUISPE ANA"),
                        List.of("MUNICIPALIDAD DE PUNO"), List.of("REPOSICION"), List.of("N"), List.of("09:40 a.m."),
                        List.of("Ruiz/Soto/Mamani"))
                .pdf();

        PlanillaLeida p = LectorPlanillas.leer(pdf);

        assertThat(p.tipo()).isEqualTo(TipoPlanilla.CUADRO);
        assertThat(p.fechas()).containsExactly(LocalDate.of(2027, 1, 4));
        assertThat(p.colegiado()).containsExactly("Ana Ruiz Paz", "Luis Soto Vera", "Rosa Mamani Cruz");
        Causa c = p.causas().getFirst();
        assertThat(c.expediente()).isEqualTo("00111-2025-0-2101-JR-LA-01");
        assertThat(c.informeOral()).isFalse();
        assertThat(c.materia()).isEqualTo("REPOSICION");
        assertThat(c.hora()).isEqualTo(LocalTime.of(9, 40));
    }

    @Test
    void unPdfQueNoEsPlanillaDevuelveNull() throws Exception {
        byte[] pdf = new PdfDePrueba().titulo("INFORME MENSUAL").columnas(100, 100)
                .fila(true, List.of("A"), List.of("B")).fila(false, List.of("1"), List.of("x")).pdf();
        assertThat(LectorPlanillas.leer(pdf)).isNull();
    }

    @Test
    void unCargoEnPluralValeParaTodosLosNombresSinCargo() {
        List<Abogado> salida = new ArrayList<>();
        Boolean apela = LectorPlanillas.abogadosAgenda(
                List.of("APELANTE", "-RUBIN DE CELIS RIVAS", "GRACIANO", "APODERADO", "-Alfonso Borges", "Rivero", "-Ana Paz", "ABOGADOS"),
                List.of("Casilla electrónica:", "58810", "Casilla judicial:", "1438"), LadoProcesal.DEMANDADO, salida);
        assertThat(apela).isTrue();
        assertThat(salida).containsExactly(
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.APODERADO, "RUBIN DE CELIS RIVAS GRACIANO", null, "58810", "1438"),
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Alfonso Borges Rivero", null, null, null),
                new Abogado(LadoProcesal.DEMANDADO, TipoRepresentante.ABOGADO, "Ana Paz", null, null, null));
    }

    @Test
    void entiendeLasHorasYLasFechasDeLasPlanillas() {
        assertThat(LectorPlanillas.hora("08.30 a.m.")).isEqualTo(LocalTime.of(8, 30));
        assertThat(LectorPlanillas.hora("12:10 p.m.")).isEqualTo(LocalTime.of(12, 10));
        assertThat(LectorPlanillas.hora("03:05 p. m.")).isEqualTo(LocalTime.of(15, 5));
        assertThat(LectorPlanillas.hora("—")).isNull();
        assertThat(LectorPlanillas.fechaEn(List.of(": 17 de DICIEMBRE de 2026"))).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(LectorPlanillas.fechaEn(List.of("EL DÍA MIÉRCOLES 1 DE SETIEMBRE DEL 2027"))).isEqualTo(LocalDate.of(2027, 9, 1));
        assertThat(LectorPlanillas.expediente(List.of("00609-", "2021-0-", "2101-JR-", "LA-01"))).isEqualTo("00609-2021-0-2101-JR-LA-01");
    }
}
