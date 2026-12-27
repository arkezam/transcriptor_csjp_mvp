package pe.csjp.transcriptor.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

public interface TrabajoTranscripcionRepository extends JpaRepository<TrabajoTranscripcion, Long> {

    /**
     * Bloquea el trabajo más antiguo en cola hasta el fin de la transacción. SKIP LOCKED salta
     * los que otra transacción ya bloqueó: dos workers nunca reciben el mismo. Requiere MySQL 8.
     */
    @Query(value = """
            select id from trabajo_transcripcion
            where estado = 'EN_COLA'
            order by id
            limit 1
            for update skip locked""", nativeQuery = true)
    Optional<Long> bloquearSiguienteEnCola();

    List<TrabajoTranscripcion> findByEstadoAndPlazoHastaBefore(EstadoTrabajo estado, Instant limite);

    List<TrabajoTranscripcion> findByAudienciaIdAndEstado(Long audienciaId, EstadoTrabajo estado);

    boolean existsByAudienciaIdAndTipoAndEstado(Long audienciaId, TipoTrabajo tipo, EstadoTrabajo estado);

    boolean existsByAudienciaIdAndTipoInAndEstadoIn(Long audienciaId, Collection<TipoTrabajo> tipos, Collection<EstadoTrabajo> estados);

    Optional<TrabajoTranscripcion> findFirstByAudienciaIdOrderByIdDesc(Long audienciaId);
}
