package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Plantilla Word del acta («contorno») de una sala. Relatoría la edita sin tocar código. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "plantilla")
public class Plantilla extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sala_id", nullable = false)
    private Sala sala;

    @Column(nullable = false, length = 150)
    private String nombre;

    /** Ruta del .docx en el almacén. */
    @Column(nullable = false, length = 500)
    private String rutaArchivo;

    @Column(nullable = false)
    private int numeroVersion;

    @Column(nullable = false)
    private boolean activa;
}
