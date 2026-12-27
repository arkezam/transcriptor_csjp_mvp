package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.gob.pj.csjpuno.sira.dominio.enums.CargoColegiado;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class MiembroColegiado {

    @Column(nullable = false, length = 200)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private CargoColegiado cargo;

    @Column(nullable = false)
    private boolean directorDebates;
}
