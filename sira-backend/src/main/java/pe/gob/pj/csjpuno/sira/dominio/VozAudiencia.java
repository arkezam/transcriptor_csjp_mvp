package pe.gob.pj.csjpuno.sira.dominio;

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
import pe.gob.pj.csjpuno.sira.dominio.enums.RolInterviniente;

/** Voz detectada por la diarización (SPEAKER_00…) y a quién corresponde. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "voz_audiencia", uniqueConstraints =
        @UniqueConstraint(name = "uk_voz_audiencia_etiqueta", columnNames = {"audiencia_id", "etiqueta"}))
public class VozAudiencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Column(nullable = false, length = 40)
    private String etiqueta;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private RolInterviniente rol;

    /** Nombre de la persona, útil para distinguir a los jueces. */
    @Column(length = 200)
    private String nombre;

    @Column(nullable = false)
    private boolean confirmada;

    private Double segundosHabla;
}
