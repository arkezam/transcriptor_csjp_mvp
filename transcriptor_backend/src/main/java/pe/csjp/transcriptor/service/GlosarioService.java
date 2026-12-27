package pe.csjp.transcriptor.service;

import java.util.List;
import pe.csjp.transcriptor.dto.request.GlosarioRequest;
import pe.csjp.transcriptor.dto.response.GlosarioResponse;

/** Glosario de Relatoría: términos y cómo los suele escribir mal la transcripción. */
public interface GlosarioService {

    List<GlosarioResponse> listar();

    GlosarioResponse crear(GlosarioRequest request);

    GlosarioResponse actualizar(Long id, GlosarioRequest request);

    void borrar(Long id);
}
