package pe.csjp.transcriptor.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.Expediente;

public interface ExpedienteRepository extends JpaRepository<Expediente, Long> {

    Optional<Expediente> findByNumero(String numero);
}
