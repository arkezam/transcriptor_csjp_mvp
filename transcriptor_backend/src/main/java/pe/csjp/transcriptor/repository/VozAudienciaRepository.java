package pe.csjp.transcriptor.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.csjp.transcriptor.entity.VozAudiencia;

public interface VozAudienciaRepository extends JpaRepository<VozAudiencia, Long> {

    List<VozAudiencia> findByAudienciaIdOrderByEtiquetaAsc(Long audienciaId);

    /** Borrar antes las intervenciones, que apuntan a la voz. */
    @Modifying(flushAutomatically = true)
    @Query("delete from VozAudiencia v where v.audiencia.id = :audienciaId")
    int borrarPorAudiencia(@Param("audienciaId") Long audienciaId);
}
