package pe.csjp.transcriptor.service.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static pe.csjp.transcriptor.entity.enums.TipoActo.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.LocalTime;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;

class ClasificadorActosTest {

    private final ClasificadorActos clasificador = new ClasificadorActos();
    private final RedactorFormulas formulas = new RedactorFormulas();

    @Test
    void clasificaLaVistaYDivideLosTurnosDelDirectorConVariosActos() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        List<Intervencion> nuevas = clasificador.clasificar(p.audiencia, p.intervenciones);

        assertThat(nuevas).hasSize(2);
        assertThat(p.intervenciones).extracting(Intervencion::getActo).containsExactly(
                INSTALACION, INSTALACION, PEDIR_ACREDITACION, ACREDITACION_PARTE, ACREDITACION_PARTE,
                PEDIR_APELACION, INFORME_APELACION, CONCEDER_PALABRA, ARGUMENTO,
                TRASLADO, CONCEDER_PALABRA, REPLICA, PREGUNTAR_MAGISTRADOS, RESPUESTA_JUEZ,
                DIFERIR_FALLO, DISPOSICION, AUTORIZA_CASILLA, CIERRE);
        assertThat(p.intervenciones).extracting(Intervencion::getOrden)
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18);

        Intervencion palabra = p.intervenciones.get(7);
        assertThat(palabra.getDestino()).isEqualTo(LadoProcesal.DEMANDADO);
        assertThat(palabra.getSeccion()).isEqualTo(SeccionActa.APELACION);
        assertThat(palabra.getTurno()).isEqualTo(ARGUMENTO);
        assertThat(p.intervenciones.get(8).getSeccion()).isEqualTo(SeccionActa.APELACION);

        Intervencion traslado = p.intervenciones.get(9);
        Intervencion replica = p.intervenciones.get(10);
        assertThat(traslado.getDestino()).isEqualTo(LadoProcesal.DEMANDANTE);
        assertThat(traslado.getTextoLiteral()).endsWith("sobre lo expuesto.");
        assertThat(replica.getTextoLiteral()).startsWith("Luego tiene la palabra");
        assertThat(replica.getInicioSeg()).isEqualTo(traslado.getPalabras().getLast().fin());
        assertThat(replica.getDestino()).isEqualTo(LadoProcesal.DEMANDADO);
        assertThat(replica.getTurno()).isEqualTo(REPLICA);

        assertThat(p.intervenciones.get(15).getSeccion()).isEqualTo(SeccionActa.EMISION);
        assertThat(p.audiencia.getAsistencia().getAbogadoDemandante()).isTrue();
        assertThat(p.audiencia.getAsistencia().getAbogadoDemandado()).isTrue();
        assertThat(p.audiencia.getAsistencia().getDemandante()).isFalse();
    }

    @Test
    void respetaLoQueRelatoriaClasificoAMano() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        Intervencion i = p.intervenciones.get(3);
        i.setActo(OMITIR);
        i.setClasificacionManual(true);

        clasificador.clasificar(p.audiencia, p.intervenciones);

        assertThat(i.getActo()).isEqualTo(OMITIR);
        assertThat(p.intervenciones.get(4).getActo()).isEqualTo(ACREDITACION_PARTE);
    }

    @Test
    void armaLasFormulasConLosDatosDeLaVista() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        List<Intervencion> l = p.intervenciones;
        clasificador.clasificar(p.audiencia, l);

        assertThat(formula(p, 2)).isEqualTo("Dispone que ambas partes del proceso, o sus abogados, procedan a acreditarse.");
        assertThat(formula(p, 5)).isEqualTo("Requiere al señor relator para que informe sobre la resolución materia de"
                + " apelación y la parte impugnante.");
        assertThat(formula(p, 7)).isEqualTo("Concede la palabra a la parte apelante para que exponga los agravios de su"
                + " recurso de apelación.");
        assertThat(formula(p, 9)).isEqualTo("Confiere traslado sobre dicho extremo a la parte demandante.");
        assertThat(formula(p, 10)).isEqualTo("Concede la palabra a la parte apelante para que formule su réplica.");
        assertThat(formula(p, 14)).isEqualTo("Informa que, debido a lo avanzado de la hora, se diferirá el fallo de la"
                + " sentencia de vista, la cual se dictará dentro del plazo de ley.");
        assertThat(formula(p, 16)).isEqualTo("Indica que se notifique por casilla electrónica.");
        // La demandada autorizó su casilla; a la demandante se le notifica por estrado el día que fija la Sala
        String sij = " Asimismo, se dispone que se incorpore al sistema SIJ la grabación de audio y video, como el índice"
                + " del acta respectiva.";
        String disposicion = "Si bien el artículo 33 de la Nueva Ley Procesal del Trabajo indica que la sentencia se debe"
                + " notificar por estrado, se prescinde de dicha forma de notificación en razón a lo expresado por la parte y"
                + " SE DISPONE que la resolución a emitirse se notificará únicamente a la casilla electrónica de la parte"
                + " demandada. En cuanto a la parte demandante, se deberá notificar por ESTRADO, este acto se realizará el día %s"
                + " a %s a fin de que se aproxime a Secretaría para que recabe una copia de la sentencia bajo apremio de"
                + " tenérsele por notificada." + sij;
        assertThat(formula(p, 15)).isEqualTo(disposicion.formatted("________", "las ________"));
        assertThat(RedactorFormulas.requiereEstrado(p.audiencia, l)).isTrue();
        p.audiencia.setFechaEstrado(LocalDate.of(2025, 12, 3));
        p.audiencia.setHoraEstrado(LocalTime.of(16, 15));
        assertThat(formula(p, 15)).isEqualTo(disposicion.formatted("miércoles 3 de diciembre del año dos mil veinticinco",
                "las cuatro de la tarde con quince minutos"));
        // Un argumento no tiene fórmula: queda por redactar
        assertThat(formulas.textoFinal(p.audiencia, l.get(8), l)).isEmpty();
        // Lo que no va al acta no tiene texto
        assertThat(formulas.textoFinal(p.audiencia, l.get(0), l)).isEmpty();
    }

    @Test
    void losResumenesTerminanConLaColaUnaSolaVez() {
        assertThat(RedactorFormulas.conCola(ARGUMENTO, "Sostiene que se revoque la sentencia."))
                .isEqualTo("Sostiene que se revoque la sentencia; más detalles registrados en el audio.");
        assertThat(RedactorFormulas.conCola(INFORME_APELACION, "Informa que es materia de apelación la sentencia; más detalles registrados en el audio."))
                .endsWith("sentencia; más detalles registrados en el audio.");
        assertThat(RedactorFormulas.conCola(ARGUMENTO, "Pide que se revoque, demás detalles registrados en audio."))
                .isEqualTo("Pide que se revoque, demás detalles registrados en audio.");
        // El informe de notificación termina con la constancia; la resolución es texto oficial
        assertThat(RedactorFormulas.conCola(INFORME_NOTIFICACION, "Se deja constancia de su inconcurrencia."))
                .isEqualTo("Se deja constancia de su inconcurrencia.");
        assertThat(RedactorFormulas.conCola(RESOLUCION, "Téngase por apersonado.")).isEqualTo("Téngase por apersonado.");
    }

    @Test
    void pideAcreditarseAUnaParteYDetectaLosSubtiposNuevos() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        clasificador.clasificar(p.audiencia, p.intervenciones);
        ClasificadorActos.Contexto ctx = new ClasificadorActos.Contexto();
        ctx.sec = SeccionActa.ACREDITACION;
        assertThat(clasificador.detectar(RolEfectivo.Grupo.DIRECTOR,
                "Bien, se decide llevar a cabo la audiencia con la parte asistente.", ctx)).isEqualTo(CONTINUAR_AUDIENCIA);
        assertThat(clasificador.detectar(RolEfectivo.Grupo.DIRECTOR,
                "Que se acredite la parte demandante o su abogado.", ctx)).isEqualTo(PEDIR_ACREDITACION);
        assertThat(ClasificadorActos.SUBTIPOS_INCIDENCIA).contains("Desistimiento", "Sustracción de la materia",
                "Arancel judicial", "Designación de procurador", "Sucesor procesal").endsWith("Otros");
    }

    @Test
    void unTramoSinVozLargoQuedaSinClasificar() {
        AudienciaDePrueba p = new AudienciaDePrueba();
        p.intervenciones.get(8).setVoz(null);
        clasificador.clasificar(p.audiencia, p.intervenciones);
        assertThat(p.intervenciones.get(8).getActo()).isEqualTo(SIN_CLASIFICAR);
    }

    private String formula(AudienciaDePrueba p, int indice) {
        TipoActo acto = p.intervenciones.get(indice).getActo();
        assertThat(acto.entraEnActa()).isTrue();
        return formulas.formula(p.audiencia, p.intervenciones.get(indice), p.intervenciones);
    }
}
