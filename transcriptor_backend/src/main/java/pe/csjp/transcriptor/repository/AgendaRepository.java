package pe.csjp.transcriptor.repository;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.Agenda;

public interface AgendaRepository extends JpaRepository<Agenda, Long> {

    Optional<Agenda> findBySalaIdAndFecha(Long salaId, LocalDate fecha);
}
