package pe.csjp.transcriptor.mapper;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.dto.response.VozResponse;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.service.reglas.RedactorFormulas;
import pe.csjp.transcriptor.util.Etiquetas;
import pe.csjp.transcriptor.util.RolEfectivo;

/**
 * A mano y no con MapStruct: la etiqueta del hablante y los textos se calculan con las reglas del acta.
 */
@Component
@RequiredArgsConstructor
public class RevisionMapper {

    private final RedactorFormulas formulas;

    public VozResponse toResponse(Audiencia a, VozAudiencia v) {
        RolEfectivo rol = v.getRol() == null ? null : new RolEfectivo(v.getRol(), v.getIndiceJuez());
        return new VozResponse(v.getId(), v.getVersion(), v.getEtiqueta(), v.getRol(), v.getIndiceJuez(),
                rol == null ? null : Etiquetas.hablante(a, rol, true, formulas.cargos()),
                v.isConfirmada(), v.getRolSugerido(), v.getIndiceJuezSugerido(), v.getMotivoSugerencia(),
                v.getSegundosHabla(), v.getIntervenciones(), v.getMuestraInicioSeg());
    }

    /** todas: las intervenciones de la audiencia, que algunas fórmulas necesitan (forma de notificación). */
    public IntervencionResponse toResponse(Audiencia a, Intervencion i, List<Intervencion> todas) {
        RolEfectivo rol = RolEfectivo.de(i);
        String formula = formulas.formula(a, i, todas);
        return new IntervencionResponse(
                i.getId(), i.getVersion(), i.getOrden(), i.getInicioSeg(), i.getFinSeg(),
                i.getVoz() == null ? null : i.getVoz().getId(),
                i.getVoz() == null ? null : i.getVoz().getEtiqueta(),
                rol == null ? null : rol.rol(),
                rol == null ? null : rol.indiceJuez(),
                i.getRolCorregido() != null,
                Etiquetas.hablante(a, rol, true, formulas.cargos()),
                i.getTextoLiteral(), i.getPalabras(),
                i.getActo(), i.getActo().getEtiqueta(), i.getActo().getTipoRedaccion(), i.getActo().entraEnActa(),
                i.getSeccion(), i.getDestino(), i.getSubtipoIncidencia(), i.getTurno(), i.isClasificacionManual(),
                i.getTextoActa(), i.getOrigenTexto(),
                formula.isEmpty() ? null : formula,
                formulas.textoFinal(a, i, todas),
                i.getCitas(), i.isConfirmada());
    }
}
