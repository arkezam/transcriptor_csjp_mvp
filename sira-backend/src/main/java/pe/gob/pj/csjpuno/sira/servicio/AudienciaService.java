package pe.gob.pj.csjpuno.sira.servicio;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.pj.csjpuno.sira.dominio.Audiencia;
import pe.gob.pj.csjpuno.sira.dominio.Expediente;
import pe.gob.pj.csjpuno.sira.dominio.MiembroColegiado;
import pe.gob.pj.csjpuno.sira.dominio.enums.LadoProcesal;
import pe.gob.pj.csjpuno.sira.error.NoEncontradoException;
import pe.gob.pj.csjpuno.sira.error.SolicitudInvalidaException;
import pe.gob.pj.csjpuno.sira.repositorio.AudienciaRepository;
import pe.gob.pj.csjpuno.sira.repositorio.ExpedienteRepository;
import pe.gob.pj.csjpuno.sira.repositorio.GrabacionRepository;
import pe.gob.pj.csjpuno.sira.web.dto.AudienciaRequest;
import pe.gob.pj.csjpuno.sira.web.dto.AudienciaResponse;
import pe.gob.pj.csjpuno.sira.web.dto.GrabacionResponse;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AudienciaService {

    private final ExpedienteRepository expedientes;
    private final AudienciaRepository audiencias;
    private final GrabacionRepository grabaciones;
    private final AuditoriaService auditoria;

    /** Crea la audiencia. Si el expediente ya existe, actualiza sus datos con los del distribuidor. */
    @Transactional
    public AudienciaResponse crear(AudienciaRequest r) {
        long directores = r.colegiado().stream().filter(AudienciaRequest.Miembro::directorDebates).count();
        if (directores != 1) {
            throw new SolicitudInvalidaException("El colegiado debe tener exactamente un director de debates.");
        }
        String numero = r.numeroExpediente().trim();
        Expediente e = expedientes.findByNumero(numero).orElseGet(Expediente::new);
        e.setNumero(numero);
        e.setMateria(r.materia());
        e.setProceso(r.proceso());
        e.setProcedencia(r.procedencia());
        e.setResolucionApelada(r.resolucionApelada());
        e.reemplazarPartes(List.of(r.demandante().aEntidad(LadoProcesal.DEMANDANTE),
                r.demandado().aEntidad(LadoProcesal.DEMANDADO)));
        expedientes.save(e);

        Audiencia a = new Audiencia();
        a.setExpediente(e);
        a.setFechaProgramada(r.fechaProgramada());
        a.setTipoResolucionApelada(r.tipoResolucionApelada());
        a.setApelante(r.apelante());
        a.setRelator(r.relator());
        a.setSecretario(r.secretario());
        r.colegiado().forEach(m -> a.getColegiado().add(new MiembroColegiado(m.nombre(), m.cargo(), m.directorDebates())));
        audiencias.save(a);
        auditoria.registrar("AUDIENCIA_CREADA", "Audiencia", a.getId(), numero);
        return AudienciaResponse.de(a, List.of());
    }

    @Transactional(readOnly = true)
    public AudienciaResponse obtener(Long id) {
        Audiencia a = audiencias.findById(id)
                .orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + id));
        List<GrabacionResponse> gs = grabaciones.findByAudienciaIdOrderByIdDesc(id).stream().map(GrabacionResponse::de).toList();
        return AudienciaResponse.de(a, gs);
    }
}
