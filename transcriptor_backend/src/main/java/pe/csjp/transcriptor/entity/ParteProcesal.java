package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;

/** Demandante o demandado. Varios en un mismo campo de la agenda (separados por « / ») son partes distintas. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "parte_procesal")
public class ParteProcesal extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expediente_id", nullable = false)
    private Expediente expediente;

    // varchar y no el enum nativo de MySQL: con ddl-auto=update, agregar un valor al enum no altera la columna
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private LadoProcesal lado;

    @Column(nullable = false, length = 300)
    private String nombre;

    /** DNI o RUC. */
    @Column(length = 15)
    private String documento;

    @Column(length = 300)
    private String domicilioProcesal;
}
