package pe.csjp.transcriptor.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Hablante;
import pe.csjp.transcriptor.dto.worker.ResultadoTranscripcionRequest.Tramo;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.repository.AlertaRevisadaRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.repository.VozAudienciaRepository;
import pe.csjp.transcriptor.service.CorreccionService;
import pe.csjp.transcriptor.service.TranscripcionService;
import pe.csjp.transcriptor.service.reglas.SugeridorRoles;
import pe.csjp.transcriptor.util.AsignadorPalabras;

@Service
@RequiredArgsConstructor
public class TranscripcionServiceImpl implements TranscripcionService {

    private final IntervencionRepository intervenciones;
    private final VozAudienciaRepository voces;
    private final AlertaRevisadaRepository revisadas;
    private final SugeridorRoles sugeridor;
    private final CorreccionService correccion;

    @Override
    @Transactional
    public void reemplazar(Audiencia a, ResultadoTranscripcionRequest r) {
        // Primero las intervenciones: apuntan a las voces
        intervenciones.borrarPorAudiencia(a.getId());
        voces.borrarPorAudiencia(a.getId());

        List<Tramo> tramos = r.utterances();
        List<List<Palabra>> palabras = AsignadorPalabras.asignar(tramos, r.words() == null ? List.of() : r.words());
        Map<String, Hablante> hablantes = r.speakers() == null ? Map.of() : r.speakers();

        Map<String, VozAudiencia> porEtiqueta = new LinkedHashMap<>();
        Map<String, Double> duracionMuestra = new LinkedHashMap<>();
        for (Tramo t : tramos) {
            if (t.speakerId() == null) {
                continue;
            }
            VozAudiencia v = porEtiqueta.computeIfAbsent(t.speakerId(), id -> nuevaVoz(a, id, hablantes.get(id)));
            v.setIntervenciones(v.getIntervenciones() + 1);
            double dur = t.end() - t.start();
            if (dur > duracionMuestra.getOrDefault(t.speakerId(), -1.0)) {
                duracionMuestra.put(t.speakerId(), dur);
                v.setMuestraInicioSeg(t.start());
            }
        }
        voces.saveAll(porEtiqueta.values());

        List<Intervencion> lista = new ArrayList<>(tramos.size());
        for (int i = 0; i < tramos.size(); i++) {
            Tramo t = tramos.get(i);
            Intervencion x = new Intervencion();
            x.setAudiencia(a);
            x.setOrden(i + 1);
            x.setInicioSeg(t.start());
            x.setFinSeg(t.end());
            x.setVoz(t.speakerId() == null ? null : porEtiqueta.get(t.speakerId()));
            x.setTextoLiteral(t.text());
            x.setPalabras(palabras.get(i));
            lista.add(x);
        }
        // Antes de sugerir roles y clasificar: nombres y términos ya corregidos
        correccion.corregir(a, lista);
        intervenciones.saveAll(lista);
        sugeridor.sugerir(a, new ArrayList<>(porEtiqueta.values()), lista);

        // Transcripción nueva: lo clasificado y lo revisado antes ya no corresponde
        revisadas.borrarPorAudiencia(a.getId());
        a.setClasificadaEn(null);
        a.setModeloIa(null);
        a.setVersionPrompt(null);
        a.setLiteralEliminadoEn(null);

        Double duracion = r.meta() != null && r.meta().duracionSeg() != null ? r.meta().duracionSeg()
                : tramos.isEmpty() ? 0.0 : tramos.getLast().end();
        a.setDuracionTranscripcionSeg(duracion);
        a.setPorVecinoPct(r.porVecinoPct());
        a.setModeloAsr(modeloAsr(r.meta()));
        a.setDiarizador(r.meta() == null ? null : r.meta().diarizador());
    }

    /** «nvidia/canary-1b-v2 · refuerzo de 42 frases»: así queda constancia de cómo se transcribió. */
    static String modeloAsr(ResultadoTranscripcionRequest.Meta m) {
        if (m == null || m.modeloAsr() == null) {
            return null;
        }
        var ref = m.refuerzo();
        String s = ref != null && ref.frases() != null && ref.frases() > 0
                ? m.modeloAsr() + " · refuerzo de " + ref.frases() + (ref.frases() == 1 ? " frase" : " frases")
                : m.modeloAsr();
        return s.length() > 150 ? s.substring(0, 150) : s;
    }

    private static VozAudiencia nuevaVoz(Audiencia a, String etiqueta, Hablante h) {
        VozAudiencia v = new VozAudiencia();
        v.setAudiencia(a);
        v.setEtiqueta(etiqueta);
        v.setSegundosHabla(h == null ? null : h.segundosHabla());
        return v;
    }
}
