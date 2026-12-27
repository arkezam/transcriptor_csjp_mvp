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
import pe.gob.pj.csjpuno.sira.dominio.enums.LadoProcesal;
import pe.gob.pj.csjpuno.sira.dominio.enums.OrigenTexto;
import pe.gob.pj.csjpuno.sira.dominio.enums.RolInterviniente;
import pe.gob.pj.csjpuno.sira.dominio.enums.SeccionActa;
import pe.gob.pj.csjpuno.sira.dominio.enums.TipoActo;

/**
 * Tramo de la audiencia con lo que se dijo y lo que va al acta.
 * El texto literal se borra al validar el acta (RA 000022-2025-CE-PJ).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "intervencion", indexes = @Index(name = "ix_intervencion_orden", columnList = "audiencia_id, orden"))
public class Intervencion extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Column(nullable = false)
    private int orden;

    @Column(nullable = false)
    private double inicioSeg;

    @Column(nullable = false)
    private double finSeg;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voz_id")
    private VozAudiencia voz;

    /** Solo si Relatoría corrige quién habla en este tramo. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private RolInterviniente rolCorregido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(40)")
    private TipoActo acto = TipoActo.SIN_CLASIFICAR;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private SeccionActa seccion;

    /** Parte a la que se refiere: traslado, uso de la palabra, notificación. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private LadoProcesal destino;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String textoLiteral;

    @Column(columnDefinition = "TEXT")
    private String textoActa;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private OrigenTexto origenTexto;

    /** Actos con efecto procesal: diferir el fallo, forma de notificación. */
    @Column(nullable = false)
    private boolean confirmada;
}
