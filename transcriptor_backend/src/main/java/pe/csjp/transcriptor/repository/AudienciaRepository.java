package pe.csjp.transcriptor.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import pe.csjp.transcriptor.dto.response.ConteoEstadoResponse;
import pe.csjp.transcriptor.entity.Audiencia;

public interface AudienciaRepository extends JpaRepository<Audiencia, Long>, JpaSpecificationExecutor<Audiencia> {

    Optional<Audiencia> findByIdExterno(String idExterno);

    /** Las audiencias de un expediente en un día: así se reconoce una causa ya importada. */
    List<Audiencia> findByExpedienteNumeroAndFechaHoraGreaterThanEqualAndFechaHoraLessThan(
            String numero, LocalDateTime desde, LocalDateTime hasta);

    /** Cifras de la bandeja. */
    @Query("""
            select new pe.csjp.transcriptor.dto.response.ConteoEstadoResponse(a.estado, count(a))
            from Audiencia a group by a.estado""")
    List<ConteoEstadoResponse> contarPorEstado();
}
