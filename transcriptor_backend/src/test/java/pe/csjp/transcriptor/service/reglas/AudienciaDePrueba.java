package pe.csjp.transcriptor.service.reglas;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.VozAudiencia;
import pe.csjp.transcriptor.entity.enums.Apelante;
import pe.csjp.transcriptor.entity.enums.CargoColegiado;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;
import org.springframework.test.util.ReflectionTestUtils;

/** Vista de la causa ficticia: el demandado apela la sentencia; dirige el debate el segundo integrante. */
public final class AudienciaDePrueba {

    public final Audiencia audiencia = new Audiencia();
    final VozAudiencia relator = voz("SPEAKER_00", RolInterviniente.RELATOR, null);
    final VozAudiencia presidente = voz("SPEAKER_01", RolInterviniente.JUEZ, 0);
    final VozAudiencia director = voz("SPEAKER_02", RolInterviniente.JUEZ, 1);
    final VozAudiencia juez = voz("SPEAKER_03", RolInterviniente.JUEZ, 2);
    final VozAudiencia abogadoDte = voz("SPEAKER_04", RolInterviniente.ABOGADO_DEMANDANTE, null);
    final VozAudiencia abogadoDdo = voz("SPEAKER_05", RolInterviniente.ABOGADO_DEMANDADO, null);
    final List<VozAudiencia> voces = List.of(relator, presidente, director, juez, abogadoDte, abogadoDdo);
    public final List<Intervencion> intervenciones = new ArrayList<>();

    public AudienciaDePrueba() {
        Expediente e = new Expediente();
        e.setNumero("00123-2025-0-2101-JR-LA-01");
        e.setMateria("Pago de beneficios sociales");
        e.setProceso("Ordinario laboral (NLPT)");
        e.setProcedencia("Primer Juzgado de Trabajo");
        e.reemplazarPartes(List.of(parte(LadoProcesal.DEMANDANTE, "Rosa Mamani Condori"),
                parte(LadoProcesal.DEMANDADO, "Empresa Andina SAC")));
        audiencia.setExpediente(e);
        audiencia.setFechaHora(LocalDateTime.of(2025, 11, 25, 9, 0));
        audiencia.setTipoResolucion(TipoResolucion.SENTENCIA);
        audiencia.setApelante(Apelante.DEMANDADO);
        audiencia.setRelator("Carlos Ramos Vilca");
        audiencia.setSecretario("Ana Flores Huanca");
        audiencia.getColegiado().addAll(List.of(
                new MiembroColegiado("Luis Apaza Choque", CargoColegiado.porPosicion(0), false),
                new MiembroColegiado("Elena Quispe Mamani", CargoColegiado.porPosicion(1), true),
                new MiembroColegiado("Jorge Cruz Ticona", CargoColegiado.porPosicion(2), false)));
        audiencia.reemplazarAbogados(List.of(abogado(LadoProcesal.DEMANDANTE, "Juan Pérez Rojas"),
                abogado(LadoProcesal.DEMANDADO, "María Torres Lima")));

        di(relator, "Señor presidente, se está grabando la audiencia.");
        di(presidente, "Buenos días, se instala la audiencia de vista de la causa, que será dirigida por la doctora Quispe como directora de debates.");
        di(director, "Procedan a acreditarse los abogados presentes, por favor.");
        di(abogadoDte, "Buenos días, abogado Juan Pérez Rojas, con registro del colegio número 1234, por la parte demandante.");
        di(abogadoDdo, "Abogada María Torres Lima, casilla electrónica 5678, por la demandada.");
        di(director, "Señor relator, informe sobre la resolución materia de apelación.");
        di(relator, "Es materia de apelación la sentencia que declara fundada la demanda, apelada por la parte demandada.");
        di(director, "Tiene la palabra el abogado de la parte demandada.");
        di(abogadoDdo, "Señores magistrados, la sentencia no valoró las boletas de pago presentadas y por ello solicitamos que se revoque en todos sus extremos.");
        di(director, "Se corre traslado al abogado de la parte demandante sobre lo expuesto. Luego tiene la palabra el abogado de la parte demandada para su réplica.");
        di(abogadoDdo, "Reitero que las boletas de pago acreditan el cumplimiento y la sentencia debe revocarse.");
        di(director, "Los señores magistrados tienen alguna pregunta?");
        di(juez, "Ninguna pregunta, señor director.");
        di(director, "Por lo avanzado de la hora se diferirá la emisión de la resolución dentro del plazo de ley. Se dispone que la resolución se notifique en sus casillas electrónicas.");
        di(abogadoDdo, "Sí, autorizo la notificación a mi casilla electrónica.");
        di(presidente, "Damos por concluida la audiencia.");
        long id = 1;
        for (VozAudiencia v : voces) {
            ReflectionTestUtils.setField(v, "id", id++);
        }
        for (Intervencion i : intervenciones) {
            ReflectionTestUtils.setField(i, "id", (long) i.getOrden());
        }
    }

    /** Como si se hubieran guardado las que salen de dividir: ids desde 100. */
    public void ponerIds() {
        long siguiente = 100;
        for (Intervencion i : intervenciones) {
            if (i.getId() == null) {
                ReflectionTestUtils.setField(i, "id", siguiente++);
            }
        }
    }

    /** Lo dice esa voz; cada palabra dura medio segundo. */
    private void di(VozAudiencia v, String texto) {
        double t = intervenciones.isEmpty() ? 0 : intervenciones.getLast().getFinSeg() + 1;
        List<Palabra> palabras = new ArrayList<>();
        for (String w : texto.split(" ")) {
            palabras.add(new Palabra(w, t, t + 0.5, 0.9));
            t += 0.5;
        }
        Intervencion i = new Intervencion();
        i.setAudiencia(audiencia);
        i.setOrden(intervenciones.size() + 1);
        i.setVoz(v);
        i.setInicioSeg(palabras.getFirst().inicio());
        i.setFinSeg(palabras.getLast().fin());
        i.setTextoLiteral(texto);
        i.setPalabras(palabras);
        intervenciones.add(i);
    }

    private VozAudiencia voz(String etiqueta, RolInterviniente rol, Integer indiceJuez) {
        VozAudiencia v = new VozAudiencia();
        v.setAudiencia(audiencia);
        v.setEtiqueta(etiqueta);
        v.setRol(rol);
        v.setIndiceJuez(indiceJuez);
        v.setConfirmada(true);
        return v;
    }

    private static ParteProcesal parte(LadoProcesal lado, String nombre) {
        ParteProcesal p = new ParteProcesal();
        p.setLado(lado);
        p.setNombre(nombre);
        return p;
    }

    private static AbogadoAudiencia abogado(LadoProcesal lado, String nombre) {
        AbogadoAudiencia a = new AbogadoAudiencia();
        a.setLado(lado);
        a.setNombre(nombre);
        return a;
    }
}
