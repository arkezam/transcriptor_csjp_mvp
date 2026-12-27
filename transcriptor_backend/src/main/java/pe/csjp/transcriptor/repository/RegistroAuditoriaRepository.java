package pe.csjp.transcriptor.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.csjp.transcriptor.entity.RegistroAuditoria;

public interface RegistroAuditoriaRepository extends JpaRepository<RegistroAuditoria, Long> {

    List<RegistroAuditoria> findByEntidadAndEntidadIdOrderByIdDesc(String entidad, Long entidadId);

    boolean existsByAccion(String accion);
}
