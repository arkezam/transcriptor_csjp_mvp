package pe.csjp.transcriptor.service;

import java.util.List;
import org.springframework.data.domain.Pageable;
import pe.csjp.transcriptor.dto.request.AudienciaRequest;
import pe.csjp.transcriptor.dto.request.DatosManualesRequest;
import pe.csjp.transcriptor.dto.request.DatosVistaRequest;
import pe.csjp.transcriptor.dto.request.FiltroBandeja;
import pe.csjp.transcriptor.dto.response.AudienciaDetalleResponse;
import pe.csjp.transcriptor.dto.response.BandejaFilaResponse;
import pe.csjp.transcriptor.dto.response.ConteoEstadoResponse;
import pe.csjp.transcriptor.dto.response.PaginaResponse;

public interface AudienciaService {

    PaginaResponse<BandejaFilaResponse> bandeja(FiltroBandeja filtro, Pageable pageable);

    List<ConteoEstadoResponse> cifras();

    AudienciaDetalleResponse obtener(Long id);

    /** Nueva audiencia a mano. Si el expediente ya existe, actualiza sus datos y sus partes. */
    AudienciaDetalleResponse crear(AudienciaRequest request);

    /** Corrige los datos del distribuidor. */
    AudienciaDetalleResponse actualizar(Long id, AudienciaRequest request);

    /** Tipo de resolución, apelante, director de debates y asistencia. */
    AudienciaDetalleResponse actualizarDatosVista(Long id, DatosVistaRequest request);

    /** Hora de inicio, hora de cierre y nota al pie del acta. */
    AudienciaDetalleResponse actualizarDatosManuales(Long id, DatosManualesRequest request);
}
