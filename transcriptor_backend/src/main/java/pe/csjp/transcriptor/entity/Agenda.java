package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Programación de un día de una sala, tal como llega de la intranet. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "agenda", uniqueConstraints = @UniqueConstraint(name = "uk_agenda_sala_fecha", columnNames = {"sala_id", "fecha"}))
public class Agenda extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sala_id", nullable = false)
    private Sala sala;

    @Column(nullable = false)
    private LocalDate fecha;

    /** Identificador en el módulo de la intranet. */
    @Column(length = 50)
    private String idExterno;

    private Instant importadaEn;
}
