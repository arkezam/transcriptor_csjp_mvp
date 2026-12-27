package pe.csjp.transcriptor.service.impl;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.dto.response.CorreccionResponse;
import pe.csjp.transcriptor.dto.response.IntervencionResponse;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.EntradaGlosario;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.exception.ConflictoException;
import pe.csjp.transcriptor.exception.NoEncontradoException;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.mapper.RevisionMapper;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.GlosarioRepository;
import pe.csjp.transcriptor.repository.IntervencionRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.CorreccionService;
import pe.csjp.transcriptor.service.reglas.CorrectorTranscripcion;
import pe.csjp.transcriptor.service.reglas.CorrectorTranscripcion.Vocabulario;
import pe.csjp.transcriptor.util.Intervenciones;
import pe.csjp.transcriptor.util.NombresIntranet;

@Service
@RequiredArgsConstructor
public class CorreccionServiceImpl implements CorreccionService {

    private final GlosarioRepository glosario;
    private final AudienciaRepository audiencias;
    private final IntervencionRepository intervenciones;
    private final RevisionMapper mapper;
    private final AuditoriaService auditoria;

    @Override
    public Vocabulario vocabulario(Audiencia a) {
        Vocabulario v = new Vocabulario();
        for (MiembroColegiado m : a.getColegiado()) {
            v.persona(m.getNombre());
        }
        v.persona(a.getRelator());
        v.persona(a.getSecretario());
        for (AbogadoAudiencia ab : a.getAbogados()) {
            nombre(v, ab.getNombre(), null);
        }
        Expediente e = a.getExpediente();
        if (e != null) {
            v.expediente(e.getNumero());
            for (ParteProcesal p : e.getPartes()) {
                nombre(v, p.getNombre(), p.getDocumento());
            }
        }
        if (a.getSala() != null) {
            v.sede(a.getSala().getSede());
        }
        for (EntradaGlosario g : glosario.findByActivoTrue()) {
            v.termino(g.getCorrecto());
            if (g.getVariantes() != null) {
                g.getVariantes().forEach(x -> v.reemplazo(x, g.getCorrecto()));
            }
        }
        return v;
    }

    private static void nombre(Vocabulario v, String nombre, String documento) {
        if (nombre == null || nombre.isBlank()) {
            return;
        }
        if (NombresIntranet.esOrganizacion(nombre, documento)) {
            v.organizacion(nombre);
        } else {
            v.persona(nombre);
        }
    }

    @Override
    public int corregir(Audiencia a, List<Intervencion> lista) {
        Vocabulario v = vocabulario(a);
        if (v.vacio()) {
            return 0;
        }
        int total = 0;
        for (Intervencion i : lista) {
            total += corregir(i, v);
        }
        return total;
    }

    /** Palabras y literal; el texto que redactó la IA y sus citas, sin marcas. */
    static int corregir(Intervencion i, Vocabulario v) {
        int n = 0;
        List<Palabra> palabras = i.getPalabras();
        if (palabras != null && !palabras.isEmpty()) {
            var r = CorrectorTranscripcion.corregir(palabras, v);
            if (r.correcciones() > 0) {
                i.setPalabras(r.palabras());
                i.setTextoLiteral(Intervenciones.unir(r.palabras()));
                n += r.correcciones();
            }
        } else if (i.getTextoLiteral() != null) {
            String t = CorrectorTranscripcion.corregirTexto(i.getTextoLiteral(), v);
            if (!t.equals(i.getTextoLiteral())) {
                i.setTextoLiteral(t);
                n++;
            }
        }
        if (i.getOrigenTexto() == OrigenTexto.IA) {
            String t = CorrectorTranscripcion.corregirTexto(i.getTextoActa(), v);
            if (t != null && !t.equals(i.getTextoActa())) {
                i.setTextoActa(t);
            }
            if (i.getCitas() != null) {
                List<String> citas = i.getCitas().stream().map(c -> CorrectorTranscripcion.corregirTexto(c, v)).toList();
                if (!citas.equals(i.getCitas())) {
                    i.setCitas(citas);
                }
            }
        }
        return n;
    }

    @Override
    @Transactional
    public CorreccionResponse corregirAudiencia(Long audienciaId) {
        Audiencia a = audiencias.findById(audienciaId)
                .orElseThrow(() -> new NoEncontradoException("No existe la audiencia " + audienciaId));
        exigirEditable(a);
        Vocabulario v = vocabulario(a);
        int cambios = 0;
        int tocadas = 0;
        for (Intervencion i : intervenciones.findByAudienciaIdOrderByOrdenAsc(audienciaId)) {
            int c = corregir(i, v);
            if (c > 0) {
                cambios += c;
                tocadas++;
            }
        }
        auditoria.registrar("TRANSCRIPCION_CORREGIDA", "Audiencia", audienciaId,
                cambios + " cambios en " + tocadas + " intervenciones");
        return new CorreccionResponse(cambios, tocadas);
    }

    @Override
    @Transactional
    public IntervencionResponse deshacer(Long intervencionId, int grupo) {
        Intervencion i = intervenciones.findById(intervencionId)
                .orElseThrow(() -> new NoEncontradoException("No existe la intervención " + intervencionId));
        Audiencia a = i.getAudiencia();
        exigirEditable(a);
        List<Palabra> p = CorrectorTranscripcion.deshacer(i.getPalabras(), grupo);
        if (p == null) {
            throw new SolicitudInvalidaException("Esa corrección no se puede deshacer aquí: no existe o quedó partida al dividir"
                    + " la intervención.");
        }
        i.setPalabras(p);
        i.setTextoLiteral(Intervenciones.unir(p));
        auditoria.registrar("CORRECCION_DESHECHA", "Intervencion", i.getId(), "grupo " + grupo);
        return mapper.toResponse(a, i, intervenciones.findByAudienciaIdOrderByOrdenAsc(a.getId()));
    }

    private static void exigirEditable(Audiencia a) {
        if (a.isValidada()) {
            throw new ConflictoException("El acta de esta audiencia ya está validada. Reábrela para editarla.");
        }
        if (!a.isRevisable()) {
            throw new ConflictoException("La transcripción no está lista para revisar (estado: " + a.getEstado().getEtiqueta() + ").");
        }
        if (a.isLiteralEliminado()) {
            throw new ConflictoException("La transcripción literal se borró al validar el acta: ya no hay nada que corregir.");
        }
    }
}
