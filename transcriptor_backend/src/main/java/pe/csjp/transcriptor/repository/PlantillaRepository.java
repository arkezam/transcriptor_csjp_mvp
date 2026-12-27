package pe.csjp.transcriptor.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.Plantilla;

public interface PlantillaRepository extends JpaRepository<Plantilla, Long> {

    Optional<Plantilla> findFirstBySalaIdAndActivaTrueOrderByNumeroVersionDesc(Long salaId);

    Optional<Plantilla> findFirstBySalaIdOrderByNumeroVersionDesc(Long salaId);

    List<Plantilla> findBySalaIdAndActivaTrue(Long salaId);
}
