package pe.csjp.transcriptor.dto.response;

import java.util.List;

/** Listas para los selectores del portal, con sus textos. */
public record CatalogoResponse(
        List<OpcionResponse> estadosAudiencia,
        List<OpcionResponse> tiposResolucion,
        List<OpcionResponse> apelantes,
        List<OpcionResponse> lados,
        List<OpcionResponse> tiposRepresentante,
        List<OpcionResponse> roles,
        List<OpcionResponse> secciones,
        List<ActoResponse> actos,
        List<String> subtiposIncidencia) {
}
