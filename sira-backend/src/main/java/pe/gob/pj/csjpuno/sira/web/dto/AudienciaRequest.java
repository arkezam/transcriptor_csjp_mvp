package pe.gob.pj.csjpuno.sira.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.gob.pj.csjpuno.sira.dominio.ParteProcesal;
import pe.gob.pj.csjpuno.sira.dominio.enums.Apelante;
import pe.gob.pj.csjpuno.sira.dominio.enums.CargoColegiado;
import pe.gob.pj.csjpuno.sira.dominio.enums.LadoProcesal;
import pe.gob.pj.csjpuno.sira.dominio.enums.TipoResolucion;

import java.time.LocalDateTime;
import java.util.List;

/** Una fila del distribuidor más los datos de la vista. */
public record AudienciaRequest(
        @NotBlank @Size(max = 40) String numeroExpediente,
        @Size(max = 200) String materia,
        @Size(max = 200) String proceso,
        @Size(max = 200) String procedencia,
        @Size(max = 150) String resolucionApelada,
        @NotNull LocalDateTime fechaProgramada,
        @NotNull TipoResolucion tipoResolucionApelada,
        Apelante apelante,
        @Size(max = 200) String relator,
        @Size(max = 200) String secretario,
        @NotEmpty @Size(max = 5) List<@Valid Miembro> colegiado,
        @NotNull @Valid Parte demandante,
        @NotNull @Valid Parte demandado) {

    public record Miembro(@NotBlank @Size(max = 200) String nombre, @NotNull CargoColegiado cargo, boolean directorDebates) {
    }

    public record Parte(
            @NotBlank @Size(max = 300) String nombre,
            @Size(max = 15) String dni,
            @Size(max = 200) String abogado,
            @Size(max = 30) String colegiatura,
            @Size(max = 30) String casillaElectronica,
            @Size(max = 30) String casillaJudicial,
            @Size(max = 300) String domicilioProcesal) {

        public ParteProcesal aEntidad(LadoProcesal lado) {
            ParteProcesal p = new ParteProcesal();
            p.setTipo(lado);
            p.setNombre(nombre);
            p.setDni(dni);
            p.setAbogado(abogado);
            p.setColegiatura(colegiatura);
            p.setCasillaElectronica(casillaElectronica);
            p.setCasillaJudicial(casillaJudicial);
            p.setDomicilioProcesal(domicilioProcesal);
            return p;
        }
    }
}
