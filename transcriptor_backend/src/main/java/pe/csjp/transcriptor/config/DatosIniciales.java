package pe.csjp.transcriptor.config;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.entity.EntradaGlosario;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.repository.GlosarioRepository;
import pe.csjp.transcriptor.repository.RegistroAuditoriaRepository;
import pe.csjp.transcriptor.repository.SalaRepository;

/** Crea la sala por defecto y los ejemplos del glosario si la base está vacía. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatosIniciales implements ApplicationRunner {

    /** Errores que ya se vieron en audiencias de la Sala, y términos que conviene reconocer. */
    private static final List<List<String>> GLOSARIO = List.of(
            List.of("demandada", "de mandada"),
            List.of("demandado", "de mandado"),
            List.of("demandante", "de mandante"),
            List.of("apersonamiento", "aposonamiento"),
            List.of("colegiatura", "colegatura"),
            List.of("casilla electrónica"),
            List.of("director de debates"),
            List.of("vista de la causa"));

    private final SalaRepository salas;
    private final GlosarioRepository glosario;
    private final RegistroAuditoriaRepository auditoria;
    private final AppProperties props;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (salas.count() == 0) {
            Sala s = new Sala();
            s.setNombre(props.salaPorDefecto().nombre());
            s.setSede(props.salaPorDefecto().sede());
            salas.save(s);
            log.info("Sala creada: {} ({})", s.getNombre(), s.getSede());
        }
        // Si Relatoría ya borró términos, el glosario vacío es a propósito: no se vuelve a llenar
        if (glosario.count() == 0 && !auditoria.existsByAccion("GLOSARIO_BORRADO")) {
            for (List<String> fila : GLOSARIO) {
                EntradaGlosario g = new EntradaGlosario();
                g.setCorrecto(fila.getFirst());
                g.setVariantes(new ArrayList<>(fila.subList(1, fila.size())));
                g.setNota("Ejemplo inicial: se puede editar o borrar.");
                glosario.save(g);
            }
            log.info("Glosario creado con {} términos de ejemplo", GLOSARIO.size());
        }
    }
}
