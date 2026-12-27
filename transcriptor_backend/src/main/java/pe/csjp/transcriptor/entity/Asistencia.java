package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Quién asistió. null: Relatoría aún no lo marca. */
@Getter
@Setter
@NoArgsConstructor
@Embeddable
public class Asistencia {

    @Column(name = "asiste_abogado_demandante")
    private Boolean abogadoDemandante;

    @Column(name = "asiste_demandante")
    private Boolean demandante;

    @Column(name = "asiste_abogado_demandado")
    private Boolean abogadoDemandado;

    @Column(name = "asiste_demandado")
    private Boolean demandado;
}
