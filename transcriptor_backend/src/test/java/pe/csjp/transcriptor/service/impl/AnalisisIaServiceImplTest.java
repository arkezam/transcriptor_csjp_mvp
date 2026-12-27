package pe.csjp.transcriptor.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoAnalisisRequest.Clasificacion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;
import pe.csjp.transcriptor.mapper.TrabajoMapper;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.ClasificacionService;
import pe.csjp.transcriptor.service.CorreccionService;
import pe.csjp.transcriptor.service.reglas.AudienciaDePrueba;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;

/** El LLM manda null en turno y subtipo cuando no aplican: no debe romper la carga del análisis. */
class AnalisisIaServiceImplTest {

    private final IntervencionRepository intervenciones = mock(IntervencionRepository.class);
    private final ClasificacionService clasificacion = mock(ClasificacionService.class);

    private AnalisisIaServiceImpl servicio;
    private AudienciaDePrueba p;
    private TrabajoTranscripcion trabajo;

    @BeforeEach
    void preparar() {
        servicio = new AnalisisIaServiceImpl(mock(AudienciaRepository.class), intervenciones,
                mock(TrabajoTranscripcionRepository.class), clasificacion, mock(TrabajoMapper.class),
                mock(AuditoriaService.class), mock(CorreccionService.class));
        p = new AudienciaDePrueba();
        ReflectionTestUtils.setField(p.audiencia, "id", 7L);
        p.audiencia.setEstado(EstadoAudiencia.ANALIZANDO);
        when(intervenciones.findByAudienciaIdOrderByOrdenAsc(7L)).thenReturn(p.intervenciones);
        when(clasificacion.vocesConfirmadas(7L)).thenReturn(true);

        trabajo = new TrabajoTranscripcion();
        trabajo.setAudiencia(p.audiencia);
        trabajo.setTipo(TipoTrabajo.ANALISIS_IA);
    }

    @Test
    void turnoNuloEnConcederPalabraQuedaEnArgumento() {
        Intervencion i = p.intervenciones.get(7);

        aplicar(new Clasificacion(i.getId(), TipoActo.CONCEDER_PALABRA, null, null, null, null));

        assertThat(i.getActo()).isEqualTo(TipoActo.CONCEDER_PALABRA);
        assertThat(i.getTurno()).isEqualTo(TipoActo.ARGUMENTO);
        assertThat(p.audiencia.getEstado()).isEqualTo(EstadoAudiencia.POR_REVISAR);
    }

    @Test
    void turnoNuloConservaElQueYaTenia() {
        Intervencion i = p.intervenciones.get(7);
        i.setTurno(TipoActo.REPLICA);

        aplicar(new Clasificacion(i.getId(), TipoActo.TRASLADO, null, null, null, null));

        assertThat(i.getTurno()).isEqualTo(TipoActo.REPLICA);
    }

    @Test
    void turnoFueraDeLaListaSeDescarta() {
        Intervencion i = p.intervenciones.get(7);

        aplicar(new Clasificacion(i.getId(), TipoActo.CONCEDER_PALABRA, null, null, null, TipoActo.CIERRE));

        assertThat(i.getTurno()).isEqualTo(TipoActo.ARGUMENTO);
    }

    @Test
    void subtipoNuloEnIncidenteQuedaEnOtros() {
        Intervencion i = p.intervenciones.get(4);

        aplicar(new Clasificacion(i.getId(), TipoActo.INFORME_INCIDENTE, null, null, null, null));

        assertThat(i.getActo()).isEqualTo(TipoActo.INFORME_INCIDENTE);
        assertThat(i.getSubtipoIncidencia()).isEqualTo(ClasificadorActos.SUBTIPOS_INCIDENCIA.getLast());
        assertThat(i.getTurno()).isNull();
    }

    @Test
    void subtipoNuloConservaElQueYaTenia() {
        Intervencion i = p.intervenciones.get(4);
        i.setSubtipoIncidencia("Medios de prueba");

        aplicar(new Clasificacion(i.getId(), TipoActo.INFORME_INCIDENTE, null, null, null, null));

        assertThat(i.getSubtipoIncidencia()).isEqualTo("Medios de prueba");
    }

    private void aplicar(Clasificacion c) {
        servicio.aplicar(trabajo, new ResultadoAnalisisRequest("modelo-prueba", "c1-r1", List.of(c), null));
    }
}
