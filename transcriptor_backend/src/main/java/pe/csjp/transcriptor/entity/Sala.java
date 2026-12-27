package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Órgano jurisdiccional. Permite extender el sistema a otras salas con su propia plantilla. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sala")
public class Sala extends EntidadBase {

    @Column(nullable = false, unique = true, length = 150)
    private String nombre;

    @Column(length = 100)
    private String sede;

    /** Identificador de la sala en el módulo de programación de audiencias de la intranet. */
    @Column(length = 50)
    private String codigoIntranet;
}
