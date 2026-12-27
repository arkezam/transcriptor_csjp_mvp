package pe.csjp.transcriptor.service.impl;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import pe.csjp.transcriptor.dto.request.AudienciaRequest;
import pe.csjp.transcriptor.dto.request.DatosManualesRequest;
import pe.csjp.transcriptor.dto.request.AudienciaRequest.AbogadoRequest;
import pe.csjp.transcriptor.dto.request.AudienciaRequest.ParteRequest;
import pe.csjp.transcriptor.dto.request.DatosVistaRequest;
import pe.csjp.transcriptor.dto.request.FiltroBandeja;
import pe.csjp.transcriptor.dto.response.AudienciaDetalleResponse;
import pe.csjp.transcriptor.dto.response.BandejaFilaResponse;
import pe.csjp.transcriptor.dto.response.ConteoEstadoResponse;
import pe.csjp.transcriptor.dto.response.PaginaResponse;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.entity.enums.CargoColegiado;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.mapper.AudienciaMapper;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.ExpedienteRepository;
import pe.csjp.transcriptor.repository.GrabacionRepository;
import pe.csjp.transcriptor.repository.SalaRepository;
import pe.csjp.transcriptor.repository.TrabajoTranscripcionRepository;
import pe.csjp.transcriptor.service.AudienciaService;
import pe.csjp.transcriptor.service.AuditoriaService;

@Service
@RequiredArgsConstructor
public class AudienciaServiceImpl implements AudienciaService {

    /** Una procuraduría puede tener a muchos abogados en la causa. */
    static final int MAX_ABOGADOS_POR_LADO = 20;

    private final AudienciaRepository audiencias;
    private final ExpedienteRepository expedientes;
    private final SalaRepository salas;
    private final GrabacionRepository grabaciones;
    private final TrabajoTranscripcionRepository trabajos;
    private final AudienciaMapper mapper;
    private final AuditoriaService auditoria;

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<BandejaFilaResponse> bandeja(FiltroBandeja filtro, Pageable pageable) {
        return PaginaResponse.de(audiencias.findAll(especificacion(filtro), pageable).map(mapper::toFila));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConteoEstadoResponse> cifras() {
        return audiencias.contarPorEstado();
    }

    @Override
    @Transactional(readOnly = true)
    public AudienciaDetalleResponse obtener(Long id) {
        return detalle(buscar(id));
    }

    @Override
    @Transactional
    public AudienciaDetalleResponse crear(AudienciaRequest r) {
        Audiencia a = new Audiencia();
        a.setSala(salaPorDefecto());
        aplicar(a, r);
        audiencias.save(a);
        auditoria.registrar("AUDIENCIA_CREADA", "Audiencia", a.getId(), a.getExpediente().getNumero());
        return detalle(a);
    }

    @Override
    @Transactional
    public AudienciaDetalleResponse actualizar(Long id, AudienciaRequest r) {
        Audiencia a = buscar(id);
        exigirEditable(a);
        aplicar(a, r);
        auditoria.registrar("AUDIENCIA_ACTUALIZADA", "Audiencia", a.getId(), a.getExpediente().getNumero());
        return detalle(a);
    }

    @Override
    @Transactional
    public AudienciaDetalleResponse actualizarDatosVista(Long id, DatosVistaRequest r) {
        Audiencia a = buscar(id);
        exigirEditable(a);
        a.setTipoResolucion(r.tipoResolucion());
        a.setApelante(r.apelante());
        if (r.indiceDirector() != null && r.indiceDirector() >= a.getColegiado().size()) {
            throw new SolicitudInvalidaException("El director de debates debe ser uno de los "
                    + a.getColegiado().size() + " miembros del colegiado.");
        }
        a.fijarDirector(r.indiceDirector());
        if (r.asistencia() != null) {
            a.setAsistencia(mapper.toEntity(r.asistencia()));
        }
        auditoria.registrar("DATOS_VISTA_ACTUALIZADOS", "Audiencia", a.getId(), null);
        return detalle(a);
    }

    // ---------- privados

    @Override
    @Transactional
    public AudienciaDetalleResponse actualizarDatosManuales(Long id, DatosManualesRequest r) {
        Audiencia a = buscar(id);
        exigirEditable(a);
        if (r.horaInicio() != null && r.horaFin() != null && r.horaFin().isBefore(r.horaInicio())) {
            throw new SolicitudInvalidaException("La hora de cierre es anterior a la de inicio.");
        }
        a.setHoraInicio(r.horaInicio());
        a.setHoraFin(r.horaFin());
        a.setNotaPie(r.notaPie() == null || r.notaPie().isBlank() ? null : r.notaPie().strip());
        a.setFechaEstrado(r.fechaEstrado());
        a.setHoraEstrado(r.horaEstrado());
        auditoria.registrar("DATOS_MANUALES", "Audiencia", a.getId(), r.horaInicio() + " - " + r.horaFin());
        return detalle(a);
    }

    private void aplicar(Audiencia a, AudienciaRequest r) {
        List<AbogadoRequest> abogados = r.abogados() == null ? List.of() : r.abogados();
        for (LadoProcesal lado : LadoProcesal.values()) {
            if (abogados.stream().filter(x -> x.lado() == lado).count() > MAX_ABOGADOS_POR_LADO) {
                throw new SolicitudInvalidaException("Un lado puede tener hasta " + MAX_ABOGADOS_POR_LADO + " abogados.");
            }
        }

        String numero = r.numeroExpediente().trim();
        Expediente e = expedientes.findByNumero(numero).orElseGet(Expediente::new);
        e.setNumero(numero);
        e.setMateria(r.materia());
        e.setProceso(r.proceso());
        e.setProcedencia(r.procedencia());
        e.setResolucionApelada(r.resolucionApelada());
        List<ParteProcesal> partes = new ArrayList<>();
        r.demandantes().forEach(p -> partes.add(parte(p, LadoProcesal.DEMANDANTE)));
        r.demandados().forEach(p -> partes.add(parte(p, LadoProcesal.DEMANDADO)));
        e.reemplazarPartes(partes);
        expedientes.save(e);

        a.setExpediente(e);
        a.setFechaHora(r.fechaHora());
        a.setOrden(r.orden());
        a.setRelator(r.relator());
        a.setSecretario(r.secretario());

        // Se conserva quién dirige el debate si sigue en la misma posición
        Integer director = a.indiceDirector();
        List<String> nombres = r.colegiado() == null ? List.of() : r.colegiado();
        a.getColegiado().clear();
        for (int i = 0; i < nombres.size(); i++) {
            a.getColegiado().add(new MiembroColegiado(nombres.get(i).trim(), CargoColegiado.porPosicion(i), Objects.equals(director, i)));
        }

        List<AbogadoAudiencia> nuevos = new ArrayList<>();
        for (int i = 0; i < abogados.size(); i++) {
            AbogadoRequest x = abogados.get(i);
            AbogadoAudiencia ab = new AbogadoAudiencia();
            ab.setLado(x.lado());
            ab.setTipo(x.tipo() == null ? TipoRepresentante.ABOGADO : x.tipo());
            ab.setNombre(x.nombre().trim());
            ab.setColegiatura(x.colegiatura());
            ab.setCasillaElectronica(x.casillaElectronica());
            ab.setCasillaJudicial(x.casillaJudicial());
            ab.setTelefono(x.telefono() == null || x.telefono().isBlank() ? null : x.telefono().strip());
            ab.setAsistio(x.asistio());
            ab.setOrden(i);
            nuevos.add(ab);
        }
        a.reemplazarAbogados(nuevos);
    }

    private static ParteProcesal parte(ParteRequest r, LadoProcesal lado) {
        ParteProcesal p = new ParteProcesal();
        p.setLado(lado);
        p.setNombre(r.nombre().trim());
        p.setDocumento(r.documento());
        p.setDomicilioProcesal(r.domicilioProcesal());
        return p;
    }

    private Audiencia buscar(Long id) {
        return audiencias.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + id));
    }

    private static void exigirEditable(Audiencia a) {
        if (a.isValidada()) {
            throw new ConflictoException("El acta de esta audiencia ya está validada. Reábrela para editarla.");
        }
    }

    private Sala salaPorDefecto() {
        return salas.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new IllegalStateException("No hay salas registradas."));
    }

    private AudienciaDetalleResponse detalle(Audiencia a) {
        return mapper.toDetalle(a,
                grabaciones.findFirstByAudienciaIdOrderByIdDesc(a.getId()).orElse(null),
                trabajos.findFirstByAudienciaIdOrderByIdDesc(a.getId()).orElse(null));
    }

    /** Filtros de la bandeja. MySQL (utf8mb4_0900_ai_ci) ya compara sin tildes ni mayúsculas. */
    private static Specification<Audiencia> especificacion(FiltroBandeja f) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (f.estado() != null) {
                ps.add(cb.equal(root.get("estado"), f.estado()));
            }
            if (f.desde() != null) {
                ps.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("fechaHora"), f.desde().atStartOfDay()));
            }
            if (f.hasta() != null) {
                ps.add(cb.lessThan(root.<LocalDateTime>get("fechaHora"), f.hasta().plusDays(1).atStartOfDay()));
            }
            if (StringUtils.hasText(f.texto())) {
                String patron = "%" + escaparLike(f.texto().trim()) + "%";
                Join<Audiencia, Expediente> exp = root.join("expediente");
                Subquery<Long> sq = query.subquery(Long.class);
                Root<ParteProcesal> parte = sq.from(ParteProcesal.class);
                sq.select(parte.<Long>get("id")).where(
                        cb.equal(parte.get("expediente"), exp),
                        cb.like(parte.<String>get("nombre"), patron, '\\'));
                ps.add(cb.or(
                        cb.like(exp.<String>get("numero"), patron, '\\'),
                        cb.like(exp.<String>get("materia"), patron, '\\'),
                        cb.exists(sq)));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
    }

    private static String escaparLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
