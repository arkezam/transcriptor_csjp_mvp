package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.gob.pj.csjpuno.sira.dominio.Grabacion;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoGrabacion;

import java.util.List;
import java.util.Optional;

public interface GrabacionRepository extends JpaRepository<Grabacion, Long> {

    Optional<Grabacion> findByUuid(String uuid);

    List<Grabacion> findByAudienciaIdOrderByIdDesc(Long audienciaId);

    Optional<Grabacion> findFirstByEstadoOrderByIdAsc(EstadoGrabacion estado);

    /** Reclama la grabación solo si sigue en el estado esperado. Devuelve 1 si la obtuvo. */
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
