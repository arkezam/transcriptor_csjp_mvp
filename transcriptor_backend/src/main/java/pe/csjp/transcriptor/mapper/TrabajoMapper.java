package pe.csjp.transcriptor.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import pe.csjp.transcriptor.dto.response.TrabajoResponse;
import pe.csjp.transcriptor.entity.TrabajoTranscripcion;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TrabajoMapper {

    TrabajoResponse toResponse(TrabajoTranscripcion trabajo);
}
