package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.enums.EstadoGrabacion;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;

/**
 * Video recibido de Meet y su audio de trabajo. El video se borra al terminar salvo
 * CONSERVAR_VIDEO=true. El uuid nombra los archivos: nunca datos de las partes.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "grabacion", indexes = @Index(name = "ix_grabacion_estado", columnList = "estado"))
public class Grabacion extends EntidadBase {

    @Column(nullable = false, unique = true, updatable = false, length = 36)
    private String uuid = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    // ---------- archivo recibido

    @Column(nullable = false, length = 255)
    private String nombreOriginal;

    @Column(nullable = false, length = 10)
    private String extension;

    @Column(length = 120)
    private String tipoContenido;

    private long tamanoBytes;

    @Column(length = 64)
    private String sha256Original;

    private Double duracionOriginalSeg;

    /** Ruta local mientras espera conversión. */
    @Column(length = 500)
    private String rutaLocal;

    /** Solo si se conserva el video. */
    @Column(length = 500)
    private String rutaVideo;

    // ---------- audio de trabajo (mono, 16 kHz)

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(10)")
    private FormatoAudio formatoAudio;

    /** Ruta relativa en el almacén. */
    @Column(length = 500)
    private String rutaAudio;

    private Long tamanoAudioBytes;

    @Column(length = 64)
    private String sha256Audio;

    private Double duracionAudioSeg;

    // ---------- control

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private EstadoGrabacion estado = EstadoGrabacion.RECIBIDA;

    @Column(nullable = false)
    private int intentos;

    @Column(length = 1000)
    private String error;

    private Instant procesadaEn;
}
