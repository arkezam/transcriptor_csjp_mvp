package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Las alertas se calculan cada vez; solo se guarda que Relatoría marcó una como revisada. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "alerta_revisada", uniqueConstraints = @UniqueConstraint(name = "uk_alerta_revisada", columnNames = {"audiencia_id", "clave"}))
public class AlertaRevisada extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Column(nullable = false, length = 200)
    private String clave;

    @Column(nullable = false, length = 120)
    private String usuario;
}
