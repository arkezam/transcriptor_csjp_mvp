package pe.csjp.transcriptor.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.VozAudienciaRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.ClasificacionService;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;
import pe.csjp.transcriptor.service.reglas.RedactorFormulas;

@Service
@RequiredArgsConstructor
public class ClasificacionServiceImpl implements ClasificacionService {

    private final IntervencionRepository intervenciones;
    private final VozAudienciaRepository voces;
    private final ClasificadorActos clasificador;
    private final AuditoriaService auditoria;

    @Override
    @Transactional
    public void clasificarPorReglas(Audiencia a) {
        List<Intervencion> lista = new ArrayList<>(intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()));
        List<Intervencion> nuevas = clasificador.clasificar(a, lista);
        intervenciones.saveAll(nuevas);
        lista.forEach(RedactorFormulas::descartarTextoIaQueNoCorresponde);
        a.setClasificadaEn(Instant.now());
        if (a.getEstado() == EstadoAudiencia.POR_IDENTIFICAR) {
            a.setEstado(EstadoAudiencia.POR_REVISAR);
        }
        auditoria.registrar("CLASIFICACION_REGLAS", "Audiencia", a.getId(),
                lista.size() + " intervenciones, " + nuevas.size() + " nuevas por división");
    }

    // Sin readOnly: se llama dentro de transacciones de escritura y debe ver sus cambios
    @Override
    @Transactional
    public boolean vocesConfirmadas(Long audienciaId) {
        List<VozAudiencia> lista = voces.findByAudienciaIdOrderByEtiquetaAsc(audienciaId);
        return !lista.isEmpty() && lista.stream().allMatch(VozAudiencia::isConfirmada);
    }
}
