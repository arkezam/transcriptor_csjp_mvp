package pe.csjp.transcriptor.mapper;

import java.util.stream.Collectors;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import pe.csjp.transcriptor.dto.AsistenciaDto;
import pe.csjp.transcriptor.dto.response.AbogadoResponse;
import pe.csjp.transcriptor.dto.response.AudienciaDetalleResponse;
import pe.csjp.transcriptor.dto.response.BandejaFilaResponse;
import pe.csjp.transcriptor.dto.response.ExpedienteResponse;
import pe.csjp.transcriptor.dto.response.MiembroColegiadoResponse;
import pe.csjp.transcriptor.dto.response.ParteResponse;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.Grabacion;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        uses = {GrabacionMapper.class, TrabajoMapper.class},
        imports = LadoProcesal.class)
public interface AudienciaMapper {

    /** Grabación y trabajo: los más recientes de la audiencia, o null. */
    @Mapping(target = "id", source = "audiencia.id")
    @Mapping(target = "estado", source = "audiencia.estado")
    @Mapping(target = "estadoEtiqueta", source = "audiencia.estado.etiqueta")
    @Mapping(target = "sala", source = "audiencia.sala.nombre")
    @Mapping(target = "grabacion", source = "grabacion")
    @Mapping(target = "trabajo", source = "trabajo")
    AudienciaDetalleResponse toDetalle(Audiencia audiencia, Grabacion grabacion, TrabajoTranscripcion trabajo);

    @Mapping(target = "numeroExpediente", source = "expediente.numero")
    @Mapping(target = "materia", source = "expediente.materia")
    @Mapping(target = "estadoEtiqueta", source = "estado.etiqueta")
    @Mapping(target = "demandantes", expression = "java(nombres(audiencia.getExpediente(), LadoProcesal.DEMANDANTE))")
    @Mapping(target = "demandados", expression = "java(nombres(audiencia.getExpediente(), LadoProcesal.DEMANDADO))")
    BandejaFilaResponse toFila(Audiencia audiencia);

    ExpedienteResponse toResponse(Expediente expediente);

    ParteResponse toResponse(ParteProcesal parte);

    AbogadoResponse toResponse(AbogadoAudiencia abogado);

    MiembroColegiadoResponse toResponse(MiembroColegiado miembro);

    AsistenciaDto toDto(Asistencia asistencia);

    Asistencia toEntity(AsistenciaDto asistencia);

    /** Varias partes de un lado, separadas por « / » como en la agenda. */
    default String nombres(Expediente expediente, LadoProcesal lado) {
        if (expediente == null) {
            return null;
        }
        return expediente.getPartes().stream()
                .filter(p -> p.getLado() == lado)
                .map(ParteProcesal::getNombre)
                .collect(Collectors.joining(" / "));
    }
}
