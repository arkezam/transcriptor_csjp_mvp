package pe.csjp.transcriptor.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.AlertaRevisada;

public interface AlertaRevisadaRepository extends JpaRepository<AlertaRevisada, Long> {

    List<AlertaRevisada> findByAudienciaId(Long audienciaId);

    Optional<AlertaRevisada> findByAudienciaIdAndClave(Long audienciaId, String clave);

    /** Al llegar una transcripción nueva: las claves apuntan a intervenciones que ya no existen. */
    @Modifying(flushAutomatically = true)
    @Query("delete from AlertaRevisada r where r.audiencia.id = :audienciaId")
    int borrarPorAudiencia(@Param("audienciaId") Long audienciaId);
}
