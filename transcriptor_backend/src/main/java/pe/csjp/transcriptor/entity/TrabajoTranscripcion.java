package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.converter.ListaIdsConverter;
import pe.csjp.transcriptor.entity.enums.EstadoTrabajo;
import pe.csjp.transcriptor.entity.enums.PasoPipeline;
import pe.csjp.transcriptor.entity.enums.TipoTrabajo;

/**
 * Cola del worker con GPU. El worker reclama un trabajo y renueva plazoHasta con cada latido.
 * Si el PC se apaga, el plazo vence y el trabajo vuelve solo a la cola.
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

    /** Solo los trabajos de transcripción llevan audio. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grabacion_id")
    private Grabacion grabacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TipoTrabajo tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private EstadoTrabajo estado = EstadoTrabajo.EN_COLA;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private PasoPipeline paso;

    /** 0 a 100. */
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

    /** REDACCION: intervenciones que Relatoría pidió redactar de nuevo. */
    @Convert(converter = ListaIdsConverter.class)
    @Column(columnDefinition = "json")
    private List<Long> intervencionesIds;
}
