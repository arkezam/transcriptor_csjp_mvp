package pe.csjp.transcriptor.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.Sala;

public interface SalaRepository extends JpaRepository<Sala, Long> {

    Optional<Sala> findFirstByOrderByIdAsc();
}
