package pe.gob.pj.csjpuno.sira.dominio;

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
import pe.gob.pj.csjpuno.sira.dominio.enums.LadoProcesal;

/** Demandante o demandado, con su abogado. Admite más de una parte por lado. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "parte_procesal")
public class ParteProcesal extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expediente_id", nullable = false)
    private Expediente expediente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private LadoProcesal tipo;

    @Column(nullable = false, length = 300)
    private String nombre;

    @Column(length = 15)
    private String dni;

    @Column(length = 200)
    private String abogado;

    @Column(length = 30)
    private String colegiatura;

    @Column(length = 30)
    private String casillaElectronica;

    @Column(length = 30)
    private String casillaJudicial;

    @Column(length = 300)
    private String domicilioProcesal;
}
