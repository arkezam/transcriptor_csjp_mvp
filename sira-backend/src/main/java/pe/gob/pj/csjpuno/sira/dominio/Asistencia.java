package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Asistencia a la vista. Combinada da los supuestos a/b/c/d + α/β/γ/δ del acta. */
@Getter
@Setter
@NoArgsConstructor
@Embeddable
public class Asistencia {

    @Column(nullable = false)
    private boolean abogadoDemandante;

    @Column(nullable = false)
    private boolean demandante;

    @Column(nullable = false)
    private boolean abogadoDemandado;

    @Column(nullable = false)
    private boolean demandado;
}
