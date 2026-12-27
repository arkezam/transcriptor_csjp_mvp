package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.Intervencion;

import java.util.List;

public interface IntervencionRepository extends JpaRepository<Intervencion, Long> {

    List<Intervencion> findByAudienciaIdOrderByOrdenAsc(Long audienciaId);
}
