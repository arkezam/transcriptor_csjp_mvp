package pe.csjp.transcriptor.controller;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.csjp.transcriptor.dto.response.ActoResponse;
import pe.csjp.transcriptor.dto.response.CatalogoResponse;
import pe.csjp.transcriptor.dto.response.OpcionResponse;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.ConEtiqueta;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;
import pe.csjp.transcriptor.service.reglas.ClasificadorActos;

/** Listas fijas para los selectores del portal. Se pide una vez al iniciar. */
@RestController
@RequestMapping("/api/catalogos")
public class CatalogoController {

    @GetMapping
    public CatalogoResponse catalogos() {
        return new CatalogoResponse(
                opciones(EstadoAudiencia.values()),
                opciones(TipoResolucion.values()),
                opciones(Apelante.values()),
                opciones(LadoProcesal.values()),
                opciones(TipoRepresentante.values()),
                opciones(RolInterviniente.values()),
                opciones(SeccionActa.values()),
                Arrays.stream(TipoActo.values()).map(ActoResponse::de).toList(),
                ClasificadorActos.SUBTIPOS_INCIDENCIA);
    }

    private static List<OpcionResponse> opciones(ConEtiqueta[] valores) {
        return Arrays.stream(valores).map(OpcionResponse::de).toList();
    }
}
