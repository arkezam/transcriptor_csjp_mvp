package pe.csjp.transcriptor.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.dto.acta.ActaResponse;
import pe.csjp.transcriptor.dto.request.ReaperturaRequest;
import pe.csjp.transcriptor.dto.request.ValidacionRequest;
import pe.csjp.transcriptor.dto.response.AlertaResponse;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Destino;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Nivel;
import pe.csjp.transcriptor.dto.response.AlertaResponse.Vista;
import pe.csjp.transcriptor.entity.ActaVersion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.entity.enums.EstadoActa;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.integration.ConversorPdf;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.integration.word.GeneradorWord;
import pe.csjp.transcriptor.integration.word.PlantillaWordPorDefecto;
import pe.csjp.transcriptor.repository.ActaVersionRepository;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.PlantillaService;
import pe.csjp.transcriptor.service.RevisionService;
import pe.csjp.transcriptor.service.reglas.ArmadorActa;
import pe.csjp.transcriptor.service.reglas.AudienciaDePrueba;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;
import pe.csjp.transcriptor.service.reglas.PropiedadesDePrueba;
import pe.csjp.transcriptor.service.reglas.RedactorFormulas;
import pe.csjp.transcriptor.util.UsuarioActual;

import java.nio.file.Path;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ActaServiceImplTest {

    @TempDir
    Path tmp;

    private final AudienciaRepository audiencias = mock(AudienciaRepository.class);
    private final IntervencionRepository intervenciones = mock(IntervencionRepository.class);
    private final ActaVersionRepository versiones = mock(ActaVersionRepository.class);
    private final TrabajoTranscripcionRepository trabajos = mock(TrabajoTranscripcionRepository.class);
    private final RevisionService revision = mock(RevisionService.class);
    private final PlantillaService plantillas = mock(PlantillaService.class);
    private final AlmacenArchivos almacen = mock(AlmacenArchivos.class);
    private final DirectoriosTrabajo dirs = mock(DirectoriosTrabajo.class);
    private final UsuarioActual usuario = mock(UsuarioActual.class);
    private final RedactorFormulas formulas = new RedactorFormulas();

    private ActaServiceImpl servicio;
    private AudienciaDePrueba p;

    @BeforeEach
    void preparar() {
        servicio = new ActaServiceImpl(audiencias, intervenciones, versiones, trabajos, revision, plantillas,
                new ArmadorActa(formulas, PropiedadesDePrueba.crear()), formulas, new GeneradorWord(),
                mock(ConversorPdf.class), almacen, dirs, mock(AuditoriaService.class), usuario, PropiedadesDePrueba.crear());

        p = new AudienciaDePrueba();
        Sala sala = new Sala();
        sala.setNombre("Sala Laboral");
        sala.setSede("Puno");
        ReflectionTestUtils.setField(sala, "id", 1L);
        p.audiencia.setSala(sala);
        ReflectionTestUtils.setField(p.audiencia, "id", 7L);
        new ClasificadorActos().clasificar(p.audiencia, p.intervenciones);
        p.ponerIds();
        p.audiencia.setEstado(EstadoAudiencia.POR_REVISAR);
        p.audiencia.setHoraInicio(LocalTime.of(9, 0));
        p.audiencia.setHoraFin(LocalTime.of(9, 40));

        when(audiencias.findById(7L)).thenReturn(Optional.of(p.audiencia));
        when(intervenciones.findByAudienciaIdOrderByOrdenAsc(7L)).thenReturn(p.intervenciones);
        when(versiones.findTopByAudienciaIdOrderByNumeroDesc(7L)).thenReturn(Optional.empty());
        when(versiones.save(any(ActaVersion.class))).thenAnswer(i -> i.getArgument(0));
        when(versiones.findByAudienciaIdOrderByNumeroDesc(7L)).thenReturn(List.of());
        when(plantillas.contenido(1L)).thenReturn(new PlantillaWordPorDefecto().crear());
        when(almacen.guardar(any(Path.class), anyString())).thenAnswer(i -> i.getArgument(1));
        when(dirs.temporal()).thenReturn(tmp);
        when(usuario.nombre()).thenReturn("Relatora de prueba");
        when(revision.alertas(7L)).thenReturn(List.of());
    }

    @Test
    void validaCongelaLasFormulasYBorraElLiteral() {
        Intervencion diferir = buscar(TipoActo.DIFERIR_FALLO);
        String formula = formulas.textoFinal(p.audiencia, diferir, p.intervenciones);
        List<Intervencion> fuera = p.intervenciones.stream().filter(i -> !i.getActo().entraEnActa()).toList();

        ActaResponse r = servicio.validar(7L, new ValidacionRequest(true, null));

        assertThat(r.validada()).isTrue();
        assertThat(r.validadaPor()).isEqualTo("Relatora de prueba");
        assertThat(r.documento().borrador()).isFalse();
        assertThat(r.literalEliminadoEn()).isNotNull();
        assertThat(p.audiencia.getEstado()).isEqualTo(EstadoAudiencia.VALIDADA);

        // La fórmula queda escrita: ya no depende del literal que se borra
        assertThat(diferir.getTextoActa()).isEqualTo(formula).isNotBlank();
        assertThat(diferir.getOrigenTexto()).isEqualTo(OrigenTexto.FORMULA);
        assertThat(p.intervenciones).filteredOn(i -> i.getActo().entraEnActa())
                .allSatisfy(i -> {
                    assertThat(i.getTextoLiteral()).isNull();
                    assertThat(i.getPalabras()).isNull();
                });
        verify(intervenciones).deleteAll(fuera);
        assertThat(fuera).extracting(Intervencion::getActo)
                .contains(TipoActo.INSTALACION, TipoActo.ACREDITACION_PARTE, TipoActo.CIERRE);

        ArgumentCaptor<ActaVersion> version = ArgumentCaptor.forClass(ActaVersion.class);
        verify(versiones).save(version.capture());
        assertThat(version.getValue().getEstado()).isEqualTo(EstadoActa.VALIDADA);
        assertThat(version.getValue().getNumero()).isEqualTo(1);
        assertThat(version.getValue().getSha256Documento()).hasSize(64);
        assertThat(version.getValue().getRutaDocumento()).isEqualTo("actas/2025/audiencia-7/acta-v1.docx");
    }

    @Test
    void noValidaConControlesAbiertos() {
        when(revision.alertas(7L)).thenReturn(List.of(
                new AlertaResponse("hf", Nivel.BLOQUEA, "Falta la hora de cierre", "", Destino.a(Vista.ACTA), false),
                new AlertaResponse("qa", Nivel.REVISAR, "Palabras sin voz", "", Destino.a(Vista.REVISION), true)));

        assertThatThrownBy(() -> servicio.validar(7L, new ValidacionRequest(true, null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Falta 1 control por resolver antes de validar: Falta la hora de cierre.");
        assertThat(p.audiencia.getEstado()).isEqualTo(EstadoAudiencia.POR_REVISAR);
        assertThat(buscar(TipoActo.DIFERIR_FALLO).getTextoLiteral()).isNotNull();
        verify(versiones, never()).save(any());
    }

    @Test
    void noValidaMientrasLaIaTrabaja() {
        when(trabajos.existsByAudienciaIdAndTipoInAndEstadoIn(eq(7L), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> servicio.validar(7L, new ValidacionRequest(true, null)))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("IA");
        verify(intervenciones, never()).deleteAll(any());
    }

    @Test
    void reabrirVuelveABorradorSinTocarLasVersiones() {
        servicio.validar(7L, new ValidacionRequest(true, null));

        ActaResponse r = servicio.reabrir(7L, new ReaperturaRequest("Faltó un nombre"));

        assertThat(r.validada()).isFalse();
        assertThat(r.documento().borrador()).isTrue();
        assertThat(p.audiencia.getEstado()).isEqualTo(EstadoAudiencia.POR_REVISAR);
        assertThat(p.audiencia.isLiteralEliminado()).isTrue();
        verify(versiones, never()).deleteAll();
        verify(audiencias, never()).deleteById(anyLong());
    }

    private Intervencion buscar(TipoActo acto) {
        return p.intervenciones.stream().filter(i -> i.getActo() == acto).findFirst().orElseThrow();
    }
}
