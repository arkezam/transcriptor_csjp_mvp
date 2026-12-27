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
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoActa;

/** Cada guardado del acta queda como versión. contenido = el acta armada en JSON. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "acta_version", uniqueConstraints =
        @UniqueConstraint(name = "uk_acta_version_numero", columnNames = {"audiencia_id", "numero"}))
public class ActaVersion extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Column(nullable = false)
    private int numero;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private EstadoActa estado = EstadoActa.BORRADOR;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String contenido;

    @Column(nullable = false, length = 120)
    private String autor;
}
