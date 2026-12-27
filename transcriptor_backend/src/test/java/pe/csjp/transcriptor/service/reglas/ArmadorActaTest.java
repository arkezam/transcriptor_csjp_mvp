package pe.csjp.transcriptor.service.reglas;

import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.dto.acta.ActaDocumento;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Dato;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Fila;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Origen;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Seccion;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Trozo;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ArmadorActaTest {

    private final ArmadorActa armador = new ArmadorActa(new RedactorFormulas(), PropiedadesDePrueba.crear());

    @Test
    void armaElContornoConLosDatosDelExpedienteYLasHorasEnLetras() {
        AudienciaDePrueba p = preparada();
        p.audiencia.setHoraInicio(LocalTime.of(9, 5));
        p.audiencia.setHoraFin(LocalTime.of(9, 31));

        ActaDocumento d = armador.armar(p.audiencia, p.intervenciones, true);

        assertThat(d.borrador()).isTrue();
        assertThat(d.titulo()).containsExactly("ACTA DE REGISTRO DE AUDIENCIA PÚBLICA DE VISTA DE LA CAUSA",
                "CON LA NUEVA LEY PROCESAL DEL TRABAJO");
        assertThat(d.tabla()).extracting(Dato::etiqueta)
                .containsExactly("EXPEDIENTE", "DEMANDANTE", "DEMANDADO", "MATERIA", "PROCEDIMIENTO", "PROCEDENCIA");
        assertThat(d.tabla()).contains(new Dato("DEMANDANTE", "Rosa Mamani Condori"), new Dato("DEMANDADO", "Empresa Andina SAC"));
        assertThat(texto(d.apertura())).isEqualTo("En la ciudad de Puno, siendo las nueve horas con cinco minutos de la "
                + "mañana del día martes veinticinco de noviembre del año dos mil veinticinco, se reunieron en la sala de "
                + "audiencias de la Sala Laboral de la Corte Superior de Justicia de Puno los señores Jueces Superiores:");
        assertThat(d.jueces()).extracting(ArmadorActaTest::texto).containsExactly("Luis Apaza Choque (presidente);",
                "Elena Quispe Mamani (primer integrante); y", "Jorge Cruz Ticona (segundo integrante).");
        assertThat(texto(d.parrafos().getFirst())).isEqualTo("Con la intervención del relator Carlos Ramos Vilca y de la "
                + "secretaria de Sala Ana Flores Huanca, a fin de llevar a cabo la audiencia de vista de la causa virtual en "
                + "el Expediente N.° 00123-2025-0-2101-JR-LA-01, seguido por Rosa Mamani Condori contra Empresa Andina SAC "
                + "sobre Pago de beneficios sociales.");
        // Dirige el primer integrante: lo anuncia el presidente
        assertThat(texto(d.parrafos().get(2))).isEqualTo("El señor presidente de la Sala Laboral da a conocer que la "
                + "audiencia de vista de la causa será dirigida por el Juez Superior Elena Quispe Mamani (director de debates).");
        assertThat(texto(d.cierre())).isEqualTo("Con lo que se dio por concluida la presente audiencia pública de Vista de la "
                + "Causa, siendo las nueve con treinta y un minutos de la mañana. De lo que doy fe.");
    }

    @Test
    void laNotaAlPieSeLlamaDesdeLosJuecesSuperiores() {
        AudienciaDePrueba p = preparada();
        p.audiencia.setNotaPie("Integra el colegiado por licencia.");

        ActaDocumento d = armador.armar(p.audiencia, p.intervenciones, true);

        assertThat(d.apertura().get(d.apertura().size() - 2)).isEqualTo(Trozo.nota());
        assertThat(d.apertura().getLast()).isEqualTo(Trozo.fijo(":"));
        // Sin hora de cierre: falta el dato manual
        assertThat(d.cierre().get(1)).isEqualTo(new Trozo(null, Origen.MANUAL, false));
    }

    @Test
    void ordenaLasSeccionesComoLasActasDeLaSala() {
        AudienciaDePrueba p = preparada();

        ActaDocumento d = armador.armar(p.audiencia, p.intervenciones, false);

        assertThat(d.secciones()).extracting(Seccion::titulo).containsExactly(
                "VERIFICACIÓN DE LA PRESENCIA DE AMBAS PARTES DEL PROCESO E INCIDENCIAS",
                "INFORME DE LA RESOLUCIÓN MATERIA DE APELACIÓN Y PARTE(S) APELANTE(S)",
                "EXPOSICIÓN ORAL DE LOS ABOGADOS ASISTENTES",
                "PREGUNTAS DE LOS JUECES SUPERIORES A LOS ABOGADOS Y/O A LAS PARTES",
                "DE LA EMISIÓN Y NOTIFICACIÓN DE LA SENTENCIA");
        // El bloque de cada parte presente va después del pedido de acreditación
        List<Fila> acr = d.secciones().getFirst().filas();
        assertThat(acr).extracting(Fila::parte).containsExactly(null, "PARTE DEMANDANTE", "PARTE DEMANDADA");
        assertThat(acr.get(1).datos()).containsExactly(new Dato("Abogado(a)", "Juan Pérez Rojas"),
                new Dato("Colegiatura", null), new Dato("Casilla electrónica", null), new Dato("Número de teléfono", null));
        assertThat(acr.getFirst().quien()).isEqualTo("Director de debates");
        assertThat(acr.getFirst().parrafos()).containsExactly("Dispone que ambas partes del proceso, o sus abogados, procedan a acreditarse.");
        assertThat(acr.getFirst().origen()).isEqualTo(OrigenTexto.FORMULA);
        assertThat(acr.getFirst().tiempo()).matches("\\d{2}:\\d{2}");

        // El informe del relator falta redactar: sin párrafos ni origen
        Fila informe = d.secciones().get(1).filas().get(1);
        assertThat(informe.quien()).isEqualTo("Relator de la Sala");
        assertThat(informe.parrafos()).isEmpty();
        assertThat(informe.origen()).isNull();

        assertThat(d.secciones().get(2).filas()).extracting(Fila::quien)
                .contains("Abogado(a) de la parte demandada (apelante)");
        assertThat(d.secciones().get(3).filas()).extracting(Fila::quien)
                .containsExactly("Director de debates", "Señor Juez superior Cruz Ticona");
    }

    @Test
    void unaParteQueNoRespondeVaEnUnaSolaLineaYSinBloque() {
        AudienciaDePrueba p = preparada();
        p.audiencia.getAsistencia().setAbogadoDemandante(false);
        p.audiencia.getAsistencia().setDemandante(false);
        Intervencion pedido = p.intervenciones.get(2);
        pedido.setDestino(LadoProcesal.DEMANDANTE);
        Intervencion notificacion = p.intervenciones.get(3);
        notificacion.setActo(TipoActo.PEDIR_NOTIFICACION);
        notificacion.setSeccion(SeccionActa.ACREDITACION);
        notificacion.setDestino(LadoProcesal.DEMANDANTE);

        List<Fila> acr = armador.armar(p.audiencia, p.intervenciones, false).secciones().getFirst().filas();

        assertThat(acr).extracting(Fila::parte).containsExactly(null, "PARTE DEMANDADA");
        assertThat(acr.getFirst().intervencionId()).isEqualTo(pedido.getId());
        assertThat(acr.getFirst().parrafos()).containsExactly("Dispone que la parte demandante, o su abogado, proceda a "
                + "acreditarse, tras no recibir respuesta, pide informe al señor relator sobre la notificación a la parte demandante.");
    }

    @Test
    void laVersionGuardadaSeLeeIgual() {
        AudienciaDePrueba p = preparada();
        ActaDocumento d = armador.armar(p.audiencia, p.intervenciones, false);
        JsonMapper json = JsonMapper.builder().build();

        assertThat(json.readValue(json.writeValueAsString(d), ActaDocumento.class)).isEqualTo(d);
    }

    @Test
    void enumeraVariasPartes() {
        assertThat(ArmadorActa.enumerar(List.of("A"))).isEqualTo("A");
        assertThat(ArmadorActa.enumerar(List.of("A", "B", "C"))).isEqualTo("A, B y C");
        assertThat(ArmadorActa.enumerar(List.of())).isNull();
        assertThat(ArmadorActa.tiempo(75.4)).isEqualTo("01:15");
        assertThat(ArmadorActa.tiempo(3725.9)).isEqualTo("1:02:05");
    }

    private static AudienciaDePrueba preparada() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        Sala s = new Sala();
        s.setNombre("Sala Laboral");
        s.setSede("Puno");
        p.audiencia.setSala(s);
        new ClasificadorActos().clasificar(p.audiencia, p.intervenciones);
        p.ponerIds();
        return p;
    }

    private static String texto(List<Trozo> l) {
        return l.stream().map(t -> t.texto() == null ? "____" : t.texto()).collect(Collectors.joining());
    }
}
