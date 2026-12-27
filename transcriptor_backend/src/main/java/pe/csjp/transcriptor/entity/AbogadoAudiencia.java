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
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;

/** Abogado, procurador o apoderado de un lado en una vista. Hasta 8 por lado. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "abogado_audiencia")
public class AbogadoAudiencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private LadoProcesal lado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TipoRepresentante tipo = TipoRepresentante.ABOGADO;

    @Column(nullable = false, length = 200)
    private String nombre;

    @Column(length = 30)
    private String colegiatura;

    @Column(length = 30)
    private String casillaElectronica;

    @Column(length = 30)
    private String casillaJudicial;

    /** Lo dice el abogado al acreditarse; va en el acta. No viene de la intranet. */
    @Column(length = 30)
    private String telefono;

    /**
     * Si asistió a la vista. null: no se indicó; el acta lo deduce de la acreditación. Sirve cuando
     * la intranet trae a todos los abogados de una procuraduría y solo uno se presenta.
     */
    private Boolean asistio;

    @Column(nullable = false)
    private int orden;
}
