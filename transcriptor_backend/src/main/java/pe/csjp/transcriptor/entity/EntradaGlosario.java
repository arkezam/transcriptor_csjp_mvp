package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.csjp.transcriptor.entity.converter.ListaTextoConverter;

/**
 * Término del glosario de Relatoría. Con variantes: cada variante que aparezca en la transcripción se
 * cambia por la forma correcta («de Mandada» → «demandada»). Sin variantes: la forma correcta se busca
 * por parecido, como los nombres de la audiencia.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "glosario")
public class EntradaGlosario extends EntidadBase {

    @Column(nullable = false, length = 200)
    private String correcto;

    /** Cómo lo suele escribir la transcripción. */
    @Convert(converter = ListaTextoConverter.class)
    @Column(columnDefinition = "json")
    private List<String> variantes = new ArrayList<>();

    @Column(nullable = false)
    private boolean activo = true;

    @Column(length = 300)
    private String nota;
}
