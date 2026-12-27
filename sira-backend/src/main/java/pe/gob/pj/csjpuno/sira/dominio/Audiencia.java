package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.gob.pj.csjpuno.sira.dominio.enums.Apelante;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoAudiencia;
import pe.gob.pj.csjpuno.sira.dominio.enums.TipoResolucion;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Una vista de la causa. Un expediente puede tener varias. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "audiencia", indexes = {
        @Index(name = "ix_audiencia_fecha", columnList = "fechaProgramada"),
        @Index(name = "ix_audiencia_estado", columnList = "estado")})
public class Audiencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expediente_id", nullable = false)
    private Expediente expediente;

    @Column(nullable = false, length = 120)
    private String sala = "Sala Laboral";

    /** Hora local de Lima, tal como figura en el distribuidor. */
    @Column(nullable = false)
    private LocalDateTime fechaProgramada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TipoResolucion tipoResolucionApelada;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private Apelante apelante;

    @Column(length = 200)
    private String relator;

    @Column(length = 200)
    private String secretario;

    @ElementCollection
    @CollectionTable(name = "audiencia_colegiado", joinColumns = @JoinColumn(name = "audiencia_id"))
    @OrderColumn(name = "orden")
    private List<MiembroColegiado> colegiado = new ArrayList<>();

    @Embedded
    private Asistencia asistencia = new Asistencia();

    /** Datos manuales del acta. */
    private LocalTime horaInicio;

    private LocalTime horaFin;

    @Column(length = 1000)
    private String notaPie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private EstadoAudiencia estado = EstadoAudiencia.PROGRAMADA;

    @Column(length = 120)
    private String validadaPor;

    private Instant validadaEn;
}
