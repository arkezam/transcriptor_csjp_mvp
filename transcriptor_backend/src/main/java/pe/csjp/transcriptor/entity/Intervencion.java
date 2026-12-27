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
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.converter.ListaTextoConverter;
import pe.csjp.transcriptor.entity.converter.PalabrasConverter;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;

/**
 * Tramo de la audiencia: lo que se dijo y lo que va al acta.
 * El texto literal y las palabras se borran al validar el acta (RA 000022-2025-CE-PJ).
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

    /** null: palabras sin voz asignada por la diarización. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voz_id")
    private VozAudiencia voz;

    /** Solo si Relatoría corrige quién habla en este tramo. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private RolInterviniente rolCorregido;

    private Integer indiceJuezCorregido;

    // ---------- lo que se dijo

    @Column(columnDefinition = "mediumtext")
    private String textoLiteral;

    @Convert(converter = PalabrasConverter.class)
    @Column(columnDefinition = "json")
    private List<Palabra> palabras;

    // ---------- lo que va al acta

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

    /** Informe de incidente: apersonamiento, nulidad de notificación, medios de prueba… */
    @Column(length = 100)
    private String subtipoIncidencia;

    /** Concede la palabra o traslado: para qué turno (ARGUMENTO, REPLICA o DUPLICA). */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private TipoActo turno;

    /** Relatoría cambió acto, sección, parte o subtipo: ni las reglas ni la IA lo sobrescriben. */
    @Column(nullable = false)
    private boolean clasificacionManual;

    @Column(columnDefinition = "text")
    private String textoActa;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private OrigenTexto origenTexto;

    /** Frases textuales que el LLM dice haber usado. El servidor verifica que estén en el literal. */
    @Convert(converter = ListaTextoConverter.class)
    @Column(columnDefinition = "json")
    private List<String> citas;

    /** Actos con efecto procesal: Relatoría confirmó el texto. */
    @Column(nullable = false)
    private boolean confirmada;
}
