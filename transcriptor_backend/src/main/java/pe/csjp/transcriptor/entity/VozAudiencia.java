package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;

/**
 * Voz detectada por la diarización (SPEAKER_00…) y a quién corresponde.
 * No se guardan huellas de voz: la identidad sale de los convocados y la confirmación de Relatoría.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "voz_audiencia", uniqueConstraints = @UniqueConstraint(name = "uk_voz_audiencia_etiqueta", columnNames = {"audiencia_id", "etiqueta"}))
public class VozAudiencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    /** SPEAKER_00, SPEAKER_01… */
    @Column(nullable = false, length = 40)
    private String etiqueta;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private RolInterviniente rol;

    /** Si rol = JUEZ: posición en el colegiado. */
    private Integer indiceJuez;

    @Column(nullable = false)
    private boolean confirmada;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private RolInterviniente rolSugerido;

    private Integer indiceJuezSugerido;

    @Column(length = 300)
    private String motivoSugerencia;

    private Double segundosHabla;

    @Column(nullable = false)
    private int intervenciones;

    /** Inicio de su intervención más larga: el fragmento que Relatoría escucha para confirmar. */
    private Double muestraInicioSeg;
}
