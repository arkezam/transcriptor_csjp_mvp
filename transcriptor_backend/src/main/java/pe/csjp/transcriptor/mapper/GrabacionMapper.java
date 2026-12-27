package pe.csjp.transcriptor.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import pe.csjp.transcriptor.dto.response.GrabacionResponse;
import pe.csjp.transcriptor.entity.Grabacion;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GrabacionMapper {

    GrabacionResponse toResponse(Grabacion grabacion);
}
