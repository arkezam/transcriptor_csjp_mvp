package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.Expediente;

import java.util.Optional;

public interface ExpedienteRepository extends JpaRepository<Expediente, Long> {

    Optional<Expediente> findByNumero(String numero);
}
