package pe.csjp.transcriptor.repository;

import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.enums.EstadoGrabacion;

public interface GrabacionRepository extends JpaRepository<Grabacion, Long> {

    Optional<Grabacion> findByUuid(String uuid);

    Optional<Grabacion> findFirstByAudienciaIdOrderByIdDesc(Long audienciaId);

    Optional<Grabacion> findFirstByEstadoOrderByIdAsc(EstadoGrabacion estado);

    boolean existsByAudienciaIdAndEstadoIn(Long audienciaId, Collection<EstadoGrabacion> estados);

    /** Toma la grabación solo si sigue en el estado esperado. Devuelve 1 si la obtuvo. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Grabacion g set g.estado = :nuevo, g.intentos = g.intentos + 1
            where g.id = :id and g.estado = :actual""")
    int reclamar(@Param("id") Long id, @Param("actual") EstadoGrabacion actual, @Param("nuevo") EstadoGrabacion nuevo);

    /** Al iniciar: lo que quedó a medias por un reinicio vuelve a la cola. */
    @Modifying(clearAutomatically = true)
    @Query("update Grabacion g set g.estado = :nuevo where g.estado = :actual")
    int cambiarEstadoMasivo(@Param("actual") EstadoGrabacion actual, @Param("nuevo") EstadoGrabacion nuevo);
}
