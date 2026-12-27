package pe.csjp.transcriptor.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.EntradaGlosario;

public interface GlosarioRepository extends JpaRepository<EntradaGlosario, Long> {

    List<EntradaGlosario> findAllByOrderByCorrectoAsc();

    List<EntradaGlosario> findByActivoTrue();
}
