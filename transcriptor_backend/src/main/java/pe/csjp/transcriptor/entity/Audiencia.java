package pe.csjp.transcriptor.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.converter.ListaTextoConverter;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.EstadoAudiencia;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;

/** Una vista de la causa. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "audiencia", indexes = {
        @Index(name = "ix_audiencia_fecha", columnList = "fechaHora"),
        @Index(name = "ix_audiencia_estado", columnList = "estado")})
public class Audiencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sala_id", nullable = false)
    private Sala sala;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agenda_id")
    private Agenda agenda;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expediente_id", nullable = false)
    private Expediente expediente;

    /** filas[].id de la agenda de la intranet: importar de nuevo actualiza y no duplica. */
    @Column(unique = true, length = 50)
    private String idExterno;

    /** Orden de la vista en la agenda del día. */
    private Integer orden;

    /** Si las partes pidieron informe oral, según la intranet. null: no se sabe. */
    private Boolean informeOral;

    /** Hora local de Lima, como figura en la agenda. */
    @Column(nullable = false)
    private LocalDateTime fechaHora;

    // ---------- datos de la vista que marca Relatoría

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private TipoResolucion tipoResolucion;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private Apelante apelante;

    @Column(length = 200)
    private String relator;

    @Column(length = 200)
    private String secretario;

    /** En orden: presidente, primer y segundo integrante. */
    @ElementCollection
    @CollectionTable(name = "audiencia_colegiado", joinColumns = @JoinColumn(name = "audiencia_id"))
    @OrderColumn(name = "orden")
    private List<MiembroColegiado> colegiado = new ArrayList<>();

    @OneToMany(mappedBy = "audiencia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lado ASC, orden ASC")
    private List<AbogadoAudiencia> abogados = new ArrayList<>();

    @Embedded
    private Asistencia asistencia = new Asistencia();

    // ---------- datos manuales del contorno

    private LocalTime horaInicio;

    private LocalTime horaFin;

    /** Día y hora en que se notifica por estrado a la parte que no autorizó su casilla electrónica. */
    private LocalDate fechaEstrado;

    private LocalTime horaEstrado;

    @Column(length = 1000)
    private String notaPie;

    /** Datos que la agenda reporta como pendientes (p. ej. colegiatura). */
    @Convert(converter = ListaTextoConverter.class)
    @Column(columnDefinition = "json")
    private List<String> avisos = new ArrayList<>();

    // ---------- transcripción recibida del worker

    private Double duracionTranscripcionSeg;

    /** % de palabras sin voz detectada cerca: sobre 5 % puede haber texto que nadie dijo. */
    private Double porVecinoPct;

    @Column(length = 150)
    private String modeloAsr;

    @Column(length = 150)
    private String diarizador;

    // ---------- clasificación y redacción

    /** Última vez que se clasificaron los actos (reglas o IA). null: aún no se analiza. */
    private Instant clasificadaEn;

    @Column(length = 150)
    private String modeloIa;

    @Column(length = 50)
    private String versionPrompt;

    // ---------- estado

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private EstadoAudiencia estado = EstadoAudiencia.PROGRAMADA;

    @Column(length = 120)
    private String validadaPor;

    private Instant validadaEn;

    /** Al validar se borró la transcripción literal: no se puede volver a clasificar ni dividir. */
    private Instant literalEliminadoEn;

    public void reemplazarAbogados(List<AbogadoAudiencia> nuevos) {
        abogados.clear();
        nuevos.forEach(x -> {
            x.setAudiencia(this);
            abogados.add(x);
        });
    }

    /** Posición en el colegiado de quien dirige el debate, o null si Relatoría no lo marcó. */
    public Integer indiceDirector() {
        for (int i = 0; i < colegiado.size(); i++) {
            if (colegiado.get(i).isDirectorDebates()) {
                return i;
            }
        }
        return null;
    }

    public void fijarDirector(Integer indice) {
        for (int i = 0; i < colegiado.size(); i++) {
            colegiado.get(i).setDirectorDebates(indice != null && indice == i);
        }
    }

    public boolean isLiteralEliminado() {
        return literalEliminadoEn != null;
    }

    public boolean isValidada() {
        return estado == EstadoAudiencia.VALIDADA;
    }

    /** Hay transcripción y se puede revisar: no está validada ni se está procesando otro audio. */
    public boolean isRevisable() {
        return estado == EstadoAudiencia.POR_IDENTIFICAR || estado == EstadoAudiencia.ANALIZANDO
                || estado == EstadoAudiencia.POR_REVISAR;
    }
}
