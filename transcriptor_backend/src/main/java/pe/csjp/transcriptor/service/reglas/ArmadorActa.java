package pe.csjp.transcriptor.service.reglas;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.dto.acta.ActaDocumento;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Dato;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Fila;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Seccion;
import pe.csjp.transcriptor.dto.acta.ActaDocumento.Trozo;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Asistencia;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;
import pe.csjp.transcriptor.entity.enums.TipoResolucion;
import pe.csjp.transcriptor.util.EnLetras;
import pe.csjp.transcriptor.util.Etiquetas;
import pe.csjp.transcriptor.util.Etiquetas.Cargos;
import pe.csjp.transcriptor.util.RolEfectivo;
import pe.csjp.transcriptor.util.Texto;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Arma el acta con los datos del distribuidor, los datos manuales y el texto de cada intervención,
 * con el orden, los títulos y la redacción de las actas de la Sala Laboral de Puno.
 */
@Component
@RequiredArgsConstructor
public class ArmadorActa {

    private static final Pattern NLPT = Pattern.compile("nueva ley|29497|nlpt");
    private static final Pattern PARRAFOS = Pattern.compile("\\n+");

    /** Títulos de las secciones, en el orden en que van en el acta. */
    enum Titulo {
        VERIFICACION("VERIFICACIÓN DE LA PRESENCIA DE AMBAS PARTES DEL PROCESO E INCIDENCIAS"),
        INCIDENCIAS("INFORME DE INCIDENCIAS O ESCRITOS PENDIENTES DE RESOLVER"),
        APELACION("INFORME DE LA RESOLUCIÓN MATERIA DE APELACIÓN Y PARTE(S) APELANTE(S)"),
        EXPOSICION("EXPOSICIÓN ORAL DE LOS ABOGADOS ASISTENTES"),
        PREGUNTAS("PREGUNTAS DE LOS JUECES SUPERIORES A LOS ABOGADOS Y/O A LAS PARTES"),
        EMISION(null),
        SIN_SECCION("SIN SECCIÓN");

        private final String texto;

        Titulo(String texto) {
            this.texto = texto;
        }
    }

    /** Dentro de la apelación, los alegatos van en «Exposición oral» y las preguntas en su propia sección. */
    private static final Set<TipoActo> EXPOSICION = EnumSet.of(TipoActo.CONCEDER_PALABRA, TipoActo.TRASLADO,
            TipoActo.ARGUMENTO, TipoActo.REPLICA, TipoActo.DUPLICA);
    private static final Set<TipoActo> PREGUNTAS = EnumSet.of(TipoActo.PREGUNTAR_MAGISTRADOS, TipoActo.RESPUESTA_JUEZ,
            TipoActo.PREGUNTA_JUEZ, TipoActo.RESPUESTA);

    private final RedactorFormulas formulas;
    private final AppProperties props;

    /** lista: todas las intervenciones de la audiencia, en orden. */
    public ActaDocumento armar(Audiencia a, List<Intervencion> lista, boolean borrador) {
        Cargos cargos = formulas.cargos();
        String sala = a.getSala().getNombre();
        String sede = a.getSala().getSede() == null ? "" : a.getSala().getSede();
        String corte = props.acta().corte();
        var e = a.getExpediente();
        String demandantes = enumerar(nombres(a, LadoProcesal.DEMANDANTE));
        String demandados = enumerar(nombres(a, LadoProcesal.DEMANDADO));
        String fecha = EnLetras.fecha(a.getFechaHora().toLocalDate());

        List<String> titulo = new ArrayList<>(List.of("ACTA DE REGISTRO DE AUDIENCIA PÚBLICA DE VISTA DE LA CAUSA"));
        if (NLPT.matcher(Texto.norm(e.getProceso())).find()) {
            titulo.add("CON LA NUEVA LEY PROCESAL DEL TRABAJO");
        }

        List<Dato> tabla = List.of(
                new Dato("EXPEDIENTE", e.getNumero()),
                new Dato("DEMANDANTE", demandantes),
                new Dato("DEMANDADO", demandados),
                new Dato("MATERIA", vacioANull(e.getMateria())),
                new Dato("PROCEDIMIENTO", vacioANull(e.getProceso())),
                new Dato("PROCEDENCIA", vacioANull(e.getProcedencia())));

        List<Trozo> apertura = new ArrayList<>(List.of(
                Trozo.fijo("En la ciudad de " + sede + ", siendo "),
                Trozo.manual(a.getHoraInicio() == null ? null : EnLetras.horaConArticulo(a.getHoraInicio())),
                Trozo.fijo(" del día "),
                Trozo.expediente(fecha, false),
                Trozo.fijo(", se reunieron en la sala de audiencias de la " + sala + " de la " + corte
                        + " los señores Jueces Superiores")));
        if (vacioANull(a.getNotaPie()) != null) {
            apertura.add(Trozo.nota());
        }
        apertura.add(Trozo.fijo(":"));

        List<List<Trozo>> jueces = new ArrayList<>();
        int n = a.getColegiado().size();
        for (int k = 0; k < n; k++) {
            MiembroColegiado m = a.getColegiado().get(k);
            String fin = k == n - 1 ? ")." : k == n - 2 ? "); y" : ");";
            jueces.add(List.of(Trozo.expediente(m.getNombre(), false),
                    Trozo.fijo(" (" + m.getCargo().getEtiqueta().toLowerCase() + fin)));
        }

        int director = RolEfectivo.director(a);
        String nombreDirector = director < n ? a.getColegiado().get(director).getNombre() : null;
        List<Trozo> conduccion = director == 0
                ? List.of(Trozo.fijo("La audiencia de vista de la causa es dirigida por el presidente de la " + sala + ", "),
                Trozo.expediente(nombreDirector, false), Trozo.fijo(" (director de debates)."))
                : List.of(Trozo.fijo("El señor presidente de la " + sala
                        + " da a conocer que la audiencia de vista de la causa será dirigida por el Juez Superior "),
                Trozo.expediente(nombreDirector, false), Trozo.fijo(" (director de debates)."));

        List<List<Trozo>> parrafos = List.of(
                List.of(Trozo.fijo("Con la intervención " + cargos.delRelator() + " "), Trozo.expediente(a.getRelator(), false),
                        Trozo.fijo(" y " + cargos.delSecretario() + " "), Trozo.expediente(a.getSecretario(), false),
                        Trozo.fijo(", a fin de llevar a cabo la audiencia de vista de la causa virtual en el Expediente N.° "),
                        Trozo.expediente(e.getNumero(), false), Trozo.fijo(", seguido por "),
                        Trozo.expediente(demandantes, false), Trozo.fijo(" contra "),
                        Trozo.expediente(demandados, false), Trozo.fijo(" sobre "),
                        Trozo.expediente(e.getMateria(), false), Trozo.fijo(".")),
                List.of(Trozo.fijo("Se deja constancia de que la presente audiencia será registrada mediante el sistema de "
                        + "grabación de audio y video, el cual permitirá verificar el desarrollo de la diligencia; las partes "
                        + "podrán acceder a copias de dicho registro.")),
                conduccion);

        List<Trozo> cierre = List.of(
                Trozo.fijo("Con lo que se dio por concluida la presente audiencia pública de Vista de la Causa, siendo "),
                Trozo.manual(a.getHoraFin() == null ? null : EnLetras.horaCierre(a.getHoraFin())),
                Trozo.fijo(". De lo que doy fe."));

        return new ActaDocumento(borrador, e.getNumero(), sala, sede, corte, fecha, titulo, tabla, apertura, jueces,
                parrafos, secciones(a, lista), cierre, vacioANull(a.getNotaPie()));
    }

    // ---------- secciones

    private List<Seccion> secciones(Audiencia a, List<Intervencion> lista) {
        List<Intervencion> enActa = lista.stream().filter(i -> i.getActo().entraEnActa()).toList();
        List<Seccion> res = new ArrayList<>();

        List<Fila> verificacion = verificacion(a, enActa, lista);
        if (!verificacion.isEmpty()) {
            res.add(new Seccion(Titulo.VERIFICACION.texto, verificacion));
        }

        Titulo actual = null;
        List<Fila> filas = null;
        for (Intervencion i : enActa) {
            if (i.getSeccion() == SeccionActa.ACREDITACION) {
                continue;
            }
            Titulo t = titulo(i, actual);
            boolean nueva = filas == null || t != actual || (i.getActo() == TipoActo.PEDIR_INCIDENTES && !filas.isEmpty());
            if (nueva) {
                if (filas != null) {
                    res.add(new Seccion(texto(a, actual), filas));
                }
                actual = t;
                filas = new ArrayList<>();
            }
            filas.add(fila(a, i, lista));
        }
        if (filas != null) {
            res.add(new Seccion(texto(a, actual), filas));
        }
        return res;
    }

    /**
     * Título de la intervención. En la apelación se avanza en orden (informe, exposición, preguntas)
     * y no se vuelve atrás: un alegato después de las preguntas queda en «Preguntas».
     */
    private static Titulo titulo(Intervencion i, Titulo actual) {
        SeccionActa s = i.getSeccion();
        if (s == null) {
            return Titulo.SIN_SECCION;
        }
        return switch (s) {
            case ACREDITACION -> Titulo.VERIFICACION;
            case INCIDENCIAS -> Titulo.INCIDENCIAS;
            case EMISION -> Titulo.EMISION;
            case APELACION -> {
                Titulo propio = EXPOSICION.contains(i.getActo()) ? Titulo.EXPOSICION
                        : PREGUNTAS.contains(i.getActo()) ? Titulo.PREGUNTAS : Titulo.APELACION;
                boolean enApelacion = actual == Titulo.APELACION || actual == Titulo.EXPOSICION || actual == Titulo.PREGUNTAS;
                if (!enApelacion) {
                    yield propio;
                }
                yield propio.ordinal() > actual.ordinal() ? propio : actual;
            }
        };
    }

    private static String texto(Audiencia a, Titulo t) {
        if (t == Titulo.EMISION) {
            return a.getTipoResolucion() == TipoResolucion.AUTO
                    ? "DE LA EMISIÓN Y NOTIFICACIÓN DEL AUTO DE VISTA" : "DE LA EMISIÓN Y NOTIFICACIÓN DE LA SENTENCIA";
        }
        return t.texto;
    }

    /**
     * Verificación de la presencia de las partes, como en las actas: el bloque con los datos de una
     * parte presente va después de que el director pide que se acredite. Si una parte no responde,
     * el pedido y el informe de notificación van en una sola línea.
     */
    private List<Fila> verificacion(Audiencia a, List<Intervencion> enActa, List<Intervencion> lista) {
        List<Intervencion> acr = enActa.stream().filter(i -> i.getSeccion() == SeccionActa.ACREDITACION).toList();
        List<Fila> filas = new ArrayList<>();
        Set<LadoProcesal> puestos = EnumSet.noneOf(LadoProcesal.class);
        int despuesDelUltimoPedido = 0;
        for (int k = 0; k < acr.size(); k++) {
            Intervencion i = acr.get(k);
            if (i.getActo() != TipoActo.PEDIR_ACREDITACION) {
                filas.add(fila(a, i, lista));
                continue;
            }
            LadoProcesal lado = i.getDestino();
            Intervencion sig = k + 1 < acr.size() ? acr.get(k + 1) : null;
            boolean juntar = lado != null && !presente(a, lado) && sig != null && sig.getActo() == TipoActo.PEDIR_NOTIFICACION
                    && (sig.getDestino() == null || sig.getDestino() == lado)
                    && i.getTextoActa() == null && sig.getTextoActa() == null;
            if (juntar) {
                filas.add(Fila.intervencion(i.getId(), tiempo(i.getInicioSeg()), quien(a, i),
                        List.of(formulas.acreditacionSinRespuesta(lado)), OrigenTexto.FORMULA));
                k++;
            } else {
                filas.add(fila(a, i, lista));
            }
            for (LadoProcesal l : lado == null ? List.of(LadoProcesal.values()) : List.of(lado)) {
                if (presente(a, l) && puestos.add(l)) {
                    filas.add(bloqueParte(a, l, lista));
                }
            }
            despuesDelUltimoPedido = filas.size();
        }
        // Parte presente sin pedido de acreditación clasificado: su bloque va igual
        for (LadoProcesal l : LadoProcesal.values()) {
            if (presente(a, l) && puestos.add(l)) {
                filas.add(despuesDelUltimoPedido++, bloqueParte(a, l, lista));
            }
        }
        return filas;
    }

    private Fila fila(Audiencia a, Intervencion i, List<Intervencion> lista) {
        String texto = formulas.textoFinal(a, i, lista);
        List<String> parrafos = PARRAFOS.splitAsStream(texto).map(String::strip).filter(p -> !p.isEmpty()).toList();
        OrigenTexto origen = parrafos.isEmpty() ? null
                : i.getTextoActa() != null && i.getOrigenTexto() != null ? i.getOrigenTexto() : OrigenTexto.FORMULA;
        return Fila.intervencion(i.getId(), tiempo(i.getInicioSeg()), quien(a, i), parrafos, origen);
    }

    private String quien(Audiencia a, Intervencion i) {
        return Etiquetas.hablante(a, RolEfectivo.de(i), true, formulas.cargos());
    }

    private static boolean presente(Audiencia a, LadoProcesal lado) {
        Asistencia as = a.getAsistencia() == null ? new Asistencia() : a.getAsistencia();
        boolean demandante = lado == LadoProcesal.DEMANDANTE;
        return Boolean.TRUE.equals(demandante ? as.getAbogadoDemandante() : as.getAbogadoDemandado())
                || Boolean.TRUE.equals(demandante ? as.getDemandante() : as.getDemandado());
    }

    /** «PARTE DEMANDADA» con abogado(a), colegiatura, casilla electrónica y teléfono de quien asistió. */
    private static Fila bloqueParte(Audiencia a, LadoProcesal lado, List<Intervencion> lista) {
        Asistencia as = a.getAsistencia() == null ? new Asistencia() : a.getAsistencia();
        boolean demandante = lado == LadoProcesal.DEMANDANTE;
        boolean asisteAbogado = Boolean.TRUE.equals(demandante ? as.getAbogadoDemandante() : as.getAbogadoDemandado());
        boolean asisteParte = Boolean.TRUE.equals(demandante ? as.getDemandante() : as.getDemandado());
        List<Dato> datos = new ArrayList<>();
        if (asisteAbogado) {
            // Solo quien asistió: lo marcado por Relatoría o lo que se deduce de la acreditación
            List<AbogadoAudiencia> abogados = AbogadosPresentes.de(a, lado, lista).abogados();
            if (abogados.isEmpty()) {
                datos.add(new Dato(TipoRepresentante.ABOGADO.getEtiqueta(), null));
                datos.add(new Dato("Colegiatura", null));
                datos.add(new Dato("Casilla electrónica", null));
                datos.add(new Dato("Número de teléfono", null));
            }
            for (AbogadoAudiencia ab : abogados) {
                datos.add(new Dato(ab.getTipo().getEtiqueta(), ab.getNombre()));
                datos.add(new Dato("Colegiatura", vacioANull(ab.getColegiatura())));
                datos.add(new Dato("Casilla electrónica", vacioANull(ab.getCasillaElectronica())));
                datos.add(new Dato("Número de teléfono", vacioANull(ab.getTelefono())));
            }
        }
        if (asisteParte) {
            for (ParteProcesal p : a.getExpediente().getPartes()) {
                if (p.getLado() == lado) {
                    datos.add(new Dato("Parte", p.getNombre()));
                    if (p.getDocumento() != null && !p.getDocumento().isBlank()) {
                        datos.add(new Dato(tipoDocumento(p.getDocumento()), p.getDocumento()));
                    }
                }
            }
        }
        return Fila.parte("PARTE " + (demandante ? "DEMANDANTE" : "DEMANDADA"), datos);
    }

    // ---------- auxiliares

    /** «01:15»: minutos y segundos desde el inicio de la grabación; «1:02:05» pasada la hora. */
    public static String tiempo(double segundos) {
        long s = (long) Math.floor(Math.max(0, segundos));
        return s < 3600 ? String.format("%02d:%02d", s / 60, s % 60)
                : String.format("%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    private static String tipoDocumento(String doc) {
        String d = doc.strip();
        return d.matches("\\d{8}") ? "DNI" : d.matches("\\d{11}") ? "RUC" : "Documento";
    }

    private static List<String> nombres(Audiencia a, LadoProcesal lado) {
        return a.getExpediente().getPartes().stream()
                .filter(p -> p.getLado() == lado).map(ParteProcesal::getNombre).filter(Objects::nonNull).toList();
    }

    /** «A», «A y B», «A, B y C». null si no hay ninguno. */
    static String enumerar(List<String> l) {
        if (l.isEmpty()) {
            return null;
        }
        if (l.size() == 1) {
            return l.getFirst();
        }
        return String.join(", ", l.subList(0, l.size() - 1)) + " y " + l.getLast();
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
