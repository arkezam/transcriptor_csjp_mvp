package pe.gob.pj.csjpuno.sira.web.dto;

import pe.gob.pj.csjpuno.sira.dominio.Audiencia;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoAudiencia;

import java.time.LocalDateTime;
import java.util.List;

public record AudienciaResponse(Long id, String numeroExpediente, String materia, LocalDateTime fechaProgramada,
                                EstadoAudiencia estado, List<GrabacionResponse> grabaciones) {

    public static AudienciaResponse de(Audiencia a, List<GrabacionResponse> grabaciones) {
        return new AudienciaResponse(a.getId(), a.getExpediente().getNumero(), a.getExpediente().getMateria(),
                a.getFechaProgramada(), a.getEstado(), grabaciones);
    }
}
