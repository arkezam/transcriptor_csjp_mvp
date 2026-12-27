package pe.csjp.transcriptor.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.csjp.transcriptor.entity.Intervencion;

public interface IntervencionRepository extends JpaRepository<Intervencion, Long> {

    List<Intervencion> findByAudienciaIdOrderByOrdenAsc(Long audienciaId);

    long countByAudienciaId(Long audienciaId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Intervencion i where i.audiencia.id = :audienciaId")
    int borrarPorAudiencia(@Param("audienciaId") Long audienciaId);

}
