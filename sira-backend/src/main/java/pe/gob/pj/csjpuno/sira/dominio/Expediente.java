package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Datos del expediente que llegan del distribuidor. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "expediente")
public class Expediente extends EntidadBase {

    @Column(nullable = false, unique = true, length = 40)
    private String numero;

    @Column(length = 200)
    private String materia;

    @Column(length = 200)
    private String proceso;

    @Column(length = 200)
    private String procedencia;

    /** Texto de la resolución apelada, p. ej. "Sentencia N° 112-2025". */
    @Column(length = 150)
    private String resolucionApelada;

    @OneToMany(mappedBy = "expediente", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("tipo ASC, id ASC")
    private List<ParteProcesal> partes = new ArrayList<>();

    public void reemplazarPartes(List<ParteProcesal> nuevas) {
        partes.clear();
        nuevas.forEach(p -> {
            p.setExpediente(this);
            partes.add(p);
        });
    }
}
