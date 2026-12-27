package pe.gob.pj.csjpuno.sira.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.gob.pj.csjpuno.sira.dominio.RegistroAuditoria;

public interface RegistroAuditoriaRepository extends JpaRepository<RegistroAuditoria, Long> {
}
