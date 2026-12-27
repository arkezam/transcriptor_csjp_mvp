package pe.csjp.transcriptor.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;

/** Datos del distribuidor: los que llegan de la agenda y se copian solos al acta. */
public record AudienciaRequest(
        @NotBlank @Size(max = 40) String numeroExpediente,
        @Size(max = 200) String materia,
        @Size(max = 200) String proceso,
        @Size(max = 200) String procedencia,
        @Size(max = 150) String resolucionApelada,
        @NotNull LocalDateTime fechaHora,
        Integer orden,
        @Size(max = 200) String relator,
        @Size(max = 200) String secretario,
        /* En orden: presidente, primer integrante, segundo integrante. */
        @Size(max = 5) List<@NotBlank @Size(max = 200) String> colegiado,
        @NotEmpty List<@Valid ParteRequest> demandantes,
        @NotEmpty List<@Valid ParteRequest> demandados,
        @Size(max = 16) List<@Valid AbogadoRequest> abogados) {

    public record ParteRequest(
            @NotBlank @Size(max = 300) String nombre,
            @Size(max = 15) String documento,
            @Size(max = 300) String domicilioProcesal) {
    }

    public record AbogadoRequest(
            @NotNull LadoProcesal lado,
            TipoRepresentante tipo,
            @NotBlank @Size(max = 200) String nombre,
            @Size(max = 30) String colegiatura,
            @Size(max = 30) String casillaElectronica,
            @Size(max = 30) String casillaJudicial,
            @Size(max = 30) String telefono,
            Boolean asistio) {
    }
}
