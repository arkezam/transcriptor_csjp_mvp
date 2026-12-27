package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.VozAudiencia;

import java.util.List;

public interface VozAudienciaRepository extends JpaRepository<VozAudiencia, Long> {

    List<VozAudiencia> findByAudienciaIdOrderByEtiquetaAsc(Long audienciaId);
}
