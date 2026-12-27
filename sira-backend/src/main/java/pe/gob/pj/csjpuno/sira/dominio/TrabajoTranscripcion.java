package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoTrabajo;

import java.time.Instant;

/**
 * Cola del worker con GPU. El worker reclama un trabajo, renueva plazoHasta mientras
 * procesa y, si el PC se apaga, el plazo vence y el trabajo vuelve a la cola.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "trabajo_transcripcion", indexes = @Index(name = "ix_trabajo_estado", columnList = "estado, id"))
public class TrabajoTranscripcion extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grabacion_id", nullable = false)
    private Grabacion grabacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private EstadoTrabajo estado = EstadoTrabajo.EN_COLA;

    /** Paso actual: asr, diarizacion, union, llm. */
    @Column(length = 40)
    private String paso;

    @Column(nullable = false)
    private int avance;

    @Column(nullable = false)
    private int intentos;

    @Column(length = 80)
    private String worker;

    private Instant plazoHasta;

    private Instant iniciadoEn;

    private Instant terminadoEn;

    @Column(length = 2000)
    private String error;
}
