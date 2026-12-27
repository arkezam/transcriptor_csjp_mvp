package pe.csjp.transcriptor.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.dto.request.GlosarioRequest;
import pe.csjp.transcriptor.dto.response.GlosarioResponse;
import pe.csjp.transcriptor.entity.EntradaGlosario;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.repository.GlosarioRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.GlosarioService;
import pe.csjp.transcriptor.util.Texto;

@Service
@RequiredArgsConstructor
public class GlosarioServiceImpl implements GlosarioService {

    private final GlosarioRepository glosario;
    private final AuditoriaService auditoria;

    @Override
    @Transactional(readOnly = true)
    public List<GlosarioResponse> listar() {
        return glosario.findAllByOrderByCorrectoAsc().stream().map(GlosarioServiceImpl::respuesta).toList();
    }

    @Override
    @Transactional
    public GlosarioResponse crear(GlosarioRequest r) {
        EntradaGlosario g = new EntradaGlosario();
        llenar(g, r);
        glosario.saveAndFlush(g);
        auditoria.registrar("GLOSARIO_CREADO", "EntradaGlosario", g.getId(), resumen(g));
        return respuesta(g);
    }

    @Override
    @Transactional
    public GlosarioResponse actualizar(Long id, GlosarioRequest r) {
        EntradaGlosario g = buscar(id);
        if (r.version() != null && !r.version().equals(g.getVersion())) {
            throw new ConflictoException("Otra persona modificó este término. Recarga el glosario.");
        }
        llenar(g, r);
        glosario.saveAndFlush(g);
        auditoria.registrar("GLOSARIO_EDITADO", "EntradaGlosario", g.getId(), resumen(g));
        return respuesta(g);
    }

    @Override
    @Transactional
    public void borrar(Long id) {
        EntradaGlosario g = buscar(id);
        glosario.delete(g);
        auditoria.registrar("GLOSARIO_BORRADO", "EntradaGlosario", id, resumen(g));
    }

    private void llenar(EntradaGlosario g, GlosarioRequest r) {
        String correcto = r.correcto().strip().replaceAll("\\s+", " ");
        String claveCorrecto = Texto.norm(correcto);
        // Variantes limpias, sin repetir, distintas de la forma correcta
        Map<String, String> variantes = new LinkedHashMap<>();
        for (String x : r.variantes() == null ? List.<String>of() : r.variantes()) {
            if (x == null || x.isBlank()) {
                continue;
            }
            String v = x.strip().replaceAll("\\s+", " ");
            if (v.equals(correcto)) {
                continue;
            }
            if (v.replaceAll("[^\\p{L}]", "").length() < 3) {
                throw new SolicitudInvalidaException("La variante «" + v + "» es muy corta: cambiaría palabras que están bien.");
            }
            variantes.putIfAbsent(Texto.norm(v), v);
        }
        for (EntradaGlosario otro : glosario.findAll()) {
            if (Objects.equals(otro.getId(), g.getId())) {
                continue;
            }
            if (Texto.norm(otro.getCorrecto()).equals(claveCorrecto)) {
                throw new SolicitudInvalidaException("«" + otro.getCorrecto() + "» ya está en el glosario: agrégale ahí la variante.");
            }
            for (String ov : otro.getVariantes() == null ? List.<String>of() : otro.getVariantes()) {
                if (variantes.containsKey(Texto.norm(ov))) {
                    throw new SolicitudInvalidaException("La variante «" + ov + "» ya corrige a «" + otro.getCorrecto() + "».");
                }
            }
        }
        g.setCorrecto(correcto);
        g.setVariantes(new ArrayList<>(variantes.values()));
        g.setActivo(r.activo() == null || r.activo());
        g.setNota(r.nota() == null || r.nota().isBlank() ? null : r.nota().strip());
    }

    private EntradaGlosario buscar(Long id) {
        return glosario.findById(id).orElseThrow(() -> new NoEncontradoException("No existe el término " + id + " del glosario"));
    }

    private static String resumen(EntradaGlosario g) {
        return g.getCorrecto() + (g.getVariantes().isEmpty() ? "" : " ← " + String.join(" | ", g.getVariantes()))
                + (g.isActivo() ? "" : " (inactivo)");
    }

    private static GlosarioResponse respuesta(EntradaGlosario g) {
        return new GlosarioResponse(g.getId(), g.getVersion(), g.getCorrecto(),
                g.getVariantes() == null ? List.of() : List.copyOf(g.getVariantes()), g.isActivo(), g.getNota(),
                g.getActualizadoEn());
    }
}
