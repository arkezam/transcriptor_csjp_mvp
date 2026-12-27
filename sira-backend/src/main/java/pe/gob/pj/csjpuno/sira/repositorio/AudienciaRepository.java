package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.Audiencia;

public interface AudienciaRepository extends JpaRepository<Audiencia, Long> {
}
