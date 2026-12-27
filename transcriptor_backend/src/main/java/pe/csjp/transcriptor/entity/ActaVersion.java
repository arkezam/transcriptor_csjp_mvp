package pe.csjp.transcriptor.entity;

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
import pe.csjp.transcriptor.entity.enums.EstadoActa;

/** Versión guardada del acta: el contenido armado, en JSON. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "acta_version", uniqueConstraints = @UniqueConstraint(name = "uk_acta_version", columnNames = {"audiencia_id", "numero"}))
public class ActaVersion extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audiencia_id", nullable = false)
    private Audiencia audiencia;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false, columnDefinition = "longtext")
    private String contenido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private EstadoActa estado = EstadoActa.BORRADOR;

    @Column(nullable = false, length = 120)
    private String autor;

    @Column(length = 500)
    private String comentario;

    /** Word de una versión validada, guardado en el almacén: se entrega siempre el mismo archivo. */
    @Column(length = 500)
    private String rutaDocumento;

    /** Huella SHA-256 de ese Word: permite comprobar que el archivo firmado es el validado. */
    @Column(length = 64)
    private String sha256Documento;
}
