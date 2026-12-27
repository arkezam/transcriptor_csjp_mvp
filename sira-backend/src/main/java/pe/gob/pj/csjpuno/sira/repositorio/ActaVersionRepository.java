package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.ActaVersion;

import java.util.Optional;

public interface ActaVersionRepository extends JpaRepository<ActaVersion, Long> {

    Optional<ActaVersion> findFirstByAudienciaIdOrderByNumeroDesc(Long audienciaId);
}
