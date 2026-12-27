package pe.csjp.transcriptor.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.ActaVersion;
import pe.csjp.transcriptor.entity.enums.EstadoActa;

public interface ActaVersionRepository extends JpaRepository<ActaVersion, Long> {

    List<ActaVersion> findByAudienciaIdOrderByNumeroDesc(Long audienciaId);

    Optional<ActaVersion> findTopByAudienciaIdOrderByNumeroDesc(Long audienciaId);

    Optional<ActaVersion> findTopByAudienciaIdAndEstadoOrderByNumeroDesc(Long audienciaId, EstadoActa estado);

    Optional<ActaVersion> findByAudienciaIdAndNumero(Long audienciaId, int numero);
}
