package pe.csjp.transcriptor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse;
import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse.Accion;
import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse.ArchivoLeido;
import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse.CausaImportada;
import pe.csjp.transcriptor.entity.AbogadoAudiencia;
import pe.csjp.transcriptor.entity.Agenda;
import pe.csjp.transcriptor.entity.Audiencia;
import pe.csjp.transcriptor.entity.Expediente;
import pe.csjp.transcriptor.entity.MiembroColegiado;
import pe.csjp.transcriptor.entity.ParteProcesal;
import pe.csjp.transcriptor.entity.Sala;
import pe.csjp.transcriptor.entity.enums.CargoColegiado;
import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.exception.SolicitudInvalidaException;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.AbogadoFinal;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.CausaCombinada;
import pe.csjp.transcriptor.integration.intranet.CombinadorPlanillas.ParteFinal;
import pe.csjp.transcriptor.integration.intranet.LectorPlanillas;
import pe.csjp.transcriptor.integration.intranet.PlanillaLeida;
import pe.csjp.transcriptor.repository.AgendaRepository;
import pe.csjp.transcriptor.repository.AudienciaRepository;
import pe.csjp.transcriptor.repository.ExpedienteRepository;
import pe.csjp.transcriptor.repository.SalaRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.service.ImportacionAgendaService;
import pe.csjp.transcriptor.util.NombresIntranet;
import pe.csjp.transcriptor.util.Texto;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImportacionAgendaServiceImpl implements ImportacionAgendaService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final AudienciaRepository audiencias;
    private final ExpedienteRepository expedientes;
    private final AgendaRepository agendas;
    private final SalaRepository salas;
    private final AuditoriaService auditoria;

    @Override
    @Transactional
    public ImportacionAgendaResponse importar(List<ArchivoPdf> archivos, boolean simular) {
        if (archivos == null || archivos.isEmpty()) {
            throw new SolicitudInvalidaException("Sube al menos un PDF de la intranet.");
        }
        List<ArchivoLeido> leidos = new ArrayList<>();
        List<PlanillaLeida> planillas = new ArrayList<>();
        for (ArchivoPdf f : archivos) {
            try {
                PlanillaLeida p = LectorPlanillas.leer(f.contenido());
                if (p == null) {
                    leidos.add(new ArchivoLeido(f.nombre(), null, 0,
                            "No es una planilla de la intranet (programación, agenda, cuadro de vistas o relación de audiencias)."));
                } else {
                    leidos.add(new ArchivoLeido(f.nombre(), p.tipo().getEtiqueta(), p.causas().size(),
                            p.causas().isEmpty() ? "No se encontró ninguna causa en la tabla." : null));
                    planillas.add(p);
                }
            } catch (IOException | RuntimeException e) {
                log.warn("No se pudo leer el PDF {}: {}", f.nombre(), e.getMessage());
                leidos.add(new ArchivoLeido(f.nombre(), null, 0, "No se pudo abrir el PDF."));
            }
        }
        if (planillas.stream().allMatch(p -> p.causas().isEmpty())) {
            throw new SolicitudInvalidaException("Ninguno de los PDF trae causas de una planilla de la intranet.");
        }

        CombinadorPlanillas.Resultado r = CombinadorPlanillas.combinar(planillas);
        Sala sala = sala(r.sala());
        Map<LocalDate, Agenda> porFecha = new HashMap<>();
        List<CausaImportada> causas = new ArrayList<>();
        int creadas = 0, actualizadas = 0, sinCambios = 0, omitidas = 0;
        for (CausaCombinada c : r.causas()) {
            Agenda agenda = porFecha.computeIfAbsent(c.fecha(), f -> agenda(sala, f));
            LocalDateTime fechaHora = c.fecha().atTime(c.hora() == null ? LocalTime.of(8, 0) : c.hora());
            List<Audiencia> existentes = audiencias.findByExpedienteNumeroAndFechaHoraGreaterThanEqualAndFechaHoraLessThan(
                    c.expediente(), c.fecha().atStartOfDay(), c.fecha().plusDays(1).atStartOfDay());
            List<String> cambios = new ArrayList<>(), avisos = new ArrayList<>(c.avisos());
            if (c.hora() == null) {
                avisos.add("La planilla no trae la hora: se puso a las 08:00.");
            }
            Accion accion;
            Audiencia a;
            if (existentes.isEmpty()) {
                a = crear(c, sala, agenda, fechaHora);
                cambios.add("Audiencia nueva");
                accion = Accion.CREADA;
                creadas++;
            } else {
                a = existentes.getFirst();
                if (a.isValidada()) {
                    avisos.add("El acta ya está validada: no se tocó.");
                    accion = Accion.OMITIDA;
                    omitidas++;
                } else {
                    completar(a, c, agenda, fechaHora, cambios, avisos);
                    accion = cambios.isEmpty() ? Accion.SIN_CAMBIOS : Accion.ACTUALIZADA;
                    if (cambios.isEmpty()) {
                        sinCambios++;
                    } else {
                        actualizadas++;
                    }
                }
                guardarAvisos(a, avisos);
            }
            causas.add(new CausaImportada(simular && accion == Accion.CREADA ? null : a.getId(), c.orden(),
                    c.expediente(), fechaHora, accion, cambios, avisos));
        }

        if (simular) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } else {
            porFecha.values().forEach(g -> g.setImportadaEn(Instant.now()));
            String nombres = String.join(", ", leidos.stream().filter(l -> l.tipo() != null).map(ArchivoLeido::tipo).toList());
            for (Agenda g : porFecha.values()) {
                auditoria.registrar("AGENDA_IMPORTADA", "Agenda", g.getId(),
                        nombres + " · " + creadas + " nuevas, " + actualizadas + " completadas, " + sinCambios + " sin cambios, "
                                + omitidas + " omitidas");
            }
            log.info("Agenda importada de {} PDF: {} nuevas, {} completadas", archivos.size(), creadas, actualizadas);
        }
        return new ImportacionAgendaResponse(simular, sala.getNombre(), leidos, creadas, actualizadas, sinCambios, omitidas,
                causas, r.avisos());
    }

    // ---------- crear

    private Audiencia crear(CausaCombinada c, Sala sala, Agenda agenda, LocalDateTime fechaHora) {
        Expediente e = expedientes.findByNumero(c.expediente()).orElse(null);
        if (e == null) {
            e = new Expediente();
            e.setNumero(c.expediente());
            e.setMateria(corto(c.materia(), 200));
            e.setProceso(corto(c.proceso(), 200));
            e.setProcedencia(corto(c.procedencia(), 200));
            e.setResolucionApelada(corto(c.resolucionApelada(), 150));
            List<ParteProcesal> partes = new ArrayList<>();
            c.demandantes().forEach(p -> partes.add(parte(p, LadoProcesal.DEMANDANTE)));
            c.demandados().forEach(p -> partes.add(parte(p, LadoProcesal.DEMANDADO)));
            e.reemplazarPartes(partes);
            expedientes.save(e);
        } else {
            completarExpediente(e, c, new ArrayList<>(), new ArrayList<>());
        }
        Audiencia a = new Audiencia();
        a.setSala(sala);
        a.setAgenda(agenda);
        a.setExpediente(e);
        a.setFechaHora(fechaHora);
        a.setOrden(c.orden());
        a.setRelator(corto(c.relator(), 200));
        a.setSecretario(corto(c.secretario(), 200));
        a.setApelante(c.apelante());
        a.setInformeOral(c.informeOral());
        for (int i = 0; i < c.colegiado().size(); i++) {
            a.getColegiado().add(new MiembroColegiado(corto(c.colegiado().get(i), 200), CargoColegiado.porPosicion(i), false));
        }
        List<AbogadoAudiencia> abogados = new ArrayList<>();
        for (AbogadoFinal x : c.abogados()) {
            abogados.add(abogado(x, abogados.size()));
        }
        a.reemplazarAbogados(abogados);
        a.getAvisos().addAll(c.avisos().stream().map(s -> "Intranet: " + s).toList());
        audiencias.save(a);
        return a;
    }

    // ---------- completar una que ya existe

    /** Solo llena lo vacío. Lo que ya tiene un valor distinto queda como aviso. */
    private void completar(Audiencia a, CausaCombinada c, Agenda agenda, LocalDateTime fechaHora,
                           List<String> cambios, List<String> avisos) {
        completarExpediente(a.getExpediente(), c, cambios, avisos);
        if (a.getAgenda() == null) {
            a.setAgenda(agenda);
        }
        if (a.getOrden() == null && c.orden() != null) {
            a.setOrden(c.orden());
            cambios.add("orden");
        }
        if (c.hora() != null && !a.getFechaHora().toLocalTime().equals(c.hora())) {
            avisos.add("La intranet programa la vista a las " + c.hora().format(HH_MM) + "; la ficha dice "
                    + a.getFechaHora().toLocalTime().format(HH_MM) + " (no se cambió).");
        }
        campo("relator", a.getRelator(), c.relator(), v -> a.setRelator(corto(v, 200)), cambios, avisos);
        campo("secretario", a.getSecretario(), c.secretario(), v -> a.setSecretario(corto(v, 200)), cambios, avisos);
        if (a.getApelante() == null && c.apelante() != null) {
            a.setApelante(c.apelante());
            cambios.add("quién apela");
        } else if (a.getApelante() != null && c.apelante() != null && a.getApelante() != c.apelante()) {
            avisos.add("Quién apela: la agenda dice «" + c.apelante().getEtiqueta() + "»; se mantuvo «"
                    + a.getApelante().getEtiqueta() + "».");
        }
        if (a.getInformeOral() == null && c.informeOral() != null) {
            a.setInformeOral(c.informeOral());
            cambios.add("informe oral");
        }
        if (a.getColegiado().isEmpty() && !c.colegiado().isEmpty()) {
            for (int i = 0; i < c.colegiado().size(); i++) {
                a.getColegiado().add(new MiembroColegiado(corto(c.colegiado().get(i), 200), CargoColegiado.porPosicion(i), false));
            }
            cambios.add("colegiado");
        } else if (!c.colegiado().isEmpty()) {
            List<String> actual = a.getColegiado().stream().map(m -> NombresIntranet.clave(m.getNombre())).toList();
            List<String> nuevo = c.colegiado().stream().map(NombresIntranet::clave).toList();
            if (!actual.equals(nuevo)) {
                avisos.add("Colegiado: la intranet dice " + String.join(", ", c.colegiado()) + " (no se cambió).");
            }
        }
        completarAbogados(a, c, cambios, avisos);
    }

    private static void completarExpediente(Expediente e, CausaCombinada c, List<String> cambios, List<String> avisos) {
        campo("materia", e.getMateria(), c.materia(), v -> e.setMateria(corto(v, 200)), cambios, avisos);
        campo("proceso", e.getProceso(), c.proceso(), v -> e.setProceso(corto(v, 200)), cambios, avisos);
        campo("procedencia", e.getProcedencia(), c.procedencia(), v -> e.setProcedencia(corto(v, 200)), cambios, avisos);
        campo("resolución apelada", e.getResolucionApelada(), c.resolucionApelada(),
                v -> e.setResolucionApelada(corto(v, 150)), cambios, avisos);
        for (LadoProcesal lado : LadoProcesal.values()) {
            List<ParteFinal> nuevas = lado == LadoProcesal.DEMANDANTE ? c.demandantes() : c.demandados();
            List<ParteProcesal> actuales = e.getPartes().stream().filter(p -> p.getLado() == lado).toList();
            if (actuales.isEmpty() && !nuevas.isEmpty()) {
                List<ParteProcesal> todas = new ArrayList<>(e.getPartes());
                nuevas.forEach(p -> todas.add(parte(p, lado)));
                e.reemplazarPartes(todas);
                cambios.add(lado == LadoProcesal.DEMANDANTE ? "demandante" : "demandado");
            } else {
                for (ParteProcesal p : actuales) {
                    nuevas.stream().filter(n -> NombresIntranet.letras(n.nombre()).equals(NombresIntranet.letras(p.getNombre())))
                            .findFirst().ifPresent(n -> {
                                if (vacio(p.getDocumento()) && !vacio(n.documento())) {
                                    p.setDocumento(corto(n.documento(), 15));
                                    cambios.add("DNI o RUC de " + p.getNombre());
                                }
                                if (vacio(p.getDomicilioProcesal()) && !vacio(n.domicilio())) {
                                    p.setDomicilioProcesal(corto(n.domicilio(), 300));
                                    cambios.add("domicilio procesal de " + p.getNombre());
                                }
                            });
                }
            }
        }
    }

    /** Lado sin abogados: se agregan todos. Con abogados: se completan los datos de los mismos y se avisa de los nuevos. */
    private static void completarAbogados(Audiencia a, CausaCombinada c, List<String> cambios, List<String> avisos) {
        List<AbogadoAudiencia> todos = new ArrayList<>(a.getAbogados());
        boolean agregados = false;
        for (LadoProcesal lado : LadoProcesal.values()) {
            List<AbogadoFinal> nuevos = c.abogados().stream().filter(x -> x.lado() == lado).toList();
            List<AbogadoAudiencia> actuales = todos.stream().filter(x -> x.getLado() == lado).toList();
            if (nuevos.isEmpty()) {
                continue;
            }
            if (actuales.isEmpty()) {
                for (AbogadoFinal x : nuevos) {
                    todos.add(abogado(x, todos.size()));
                }
                agregados = true;
                cambios.add("abogados de la " + (lado == LadoProcesal.DEMANDANTE ? "parte demandante" : "parte demandada"));
                continue;
            }
            int sinFicha = 0;
            for (AbogadoFinal x : nuevos) {
                AbogadoAudiencia mismo = actuales.stream()
                        .filter(y -> NombresIntranet.letras(y.getNombre()).equals(NombresIntranet.letras(x.nombre())))
                        .findFirst().orElse(null);
                if (mismo == null) {
                    sinFicha++;
                    continue;
                }
                if (vacio(mismo.getColegiatura()) && !vacio(x.colegiatura())) {
                    mismo.setColegiatura(corto(x.colegiatura(), 30));
                    cambios.add("colegiatura de " + mismo.getNombre());
                }
                if (vacio(mismo.getCasillaElectronica()) && !vacio(x.casillaElectronica())) {
                    mismo.setCasillaElectronica(corto(x.casillaElectronica(), 30));
                    cambios.add("casilla electrónica de " + mismo.getNombre());
                }
                if (vacio(mismo.getCasillaJudicial()) && !vacio(x.casillaJudicial())) {
                    mismo.setCasillaJudicial(corto(x.casillaJudicial(), 30));
                    cambios.add("casilla judicial de " + mismo.getNombre());
                }
            }
            if (sinFicha > 0) {
                avisos.add("La intranet registra " + sinFicha + (sinFicha == 1 ? " abogado" : " abogados") + " más para la "
                        + (lado == LadoProcesal.DEMANDANTE ? "parte demandante" : "parte demandada") + " (no se agregaron).");
            }
        }
        if (agregados) {
            todos.sort(Comparator.comparing((AbogadoAudiencia x) -> x.getLado()).thenComparingInt(AbogadoAudiencia::getOrden));
            for (int i = 0; i < todos.size(); i++) {
                todos.get(i).setOrden(i);
            }
            a.reemplazarAbogados(todos);
        }
    }

    private static void campo(String etiqueta, String actual, String nuevo, Consumer<String> fijar,
                              List<String> cambios, List<String> avisos) {
        if (vacio(nuevo)) {
            return;
        }
        if (vacio(actual)) {
            fijar.accept(nuevo);
            cambios.add(etiqueta);
        } else if (!Texto.norm(actual).equals(Texto.norm(nuevo))) {
            avisos.add(primeraMayuscula(etiqueta) + ": la intranet dice «" + nuevo + "»; se mantuvo «" + actual + "».");
        }
    }

    /** Los avisos de la importación quedan en la audiencia, sin repetirse. */
    private static void guardarAvisos(Audiencia a, List<String> avisos) {
        if (a.getAvisos() == null) {
            a.setAvisos(new ArrayList<>());
        }
        for (String s : avisos) {
            String aviso = "Intranet: " + s;
            if (!a.getAvisos().contains(aviso)) {
                a.getAvisos().add(aviso);
            }
        }
    }

    // ---------- piezas

    private static ParteProcesal parte(ParteFinal p, LadoProcesal lado) {
        ParteProcesal x = new ParteProcesal();
        x.setLado(lado);
        x.setNombre(corto(p.nombre(), 300));
        x.setDocumento(corto(p.documento(), 15));
        x.setDomicilioProcesal(corto(p.domicilio(), 300));
        return x;
    }

    private static AbogadoAudiencia abogado(AbogadoFinal x, int orden) {
        AbogadoAudiencia ab = new AbogadoAudiencia();
        ab.setLado(x.lado());
        ab.setTipo(x.tipo());
        ab.setNombre(corto(x.nombre(), 200));
        ab.setColegiatura(corto(x.colegiatura(), 30));
        ab.setCasillaElectronica(corto(x.casillaElectronica(), 30));
        ab.setCasillaJudicial(corto(x.casillaJudicial(), 30));
        ab.setOrden(orden);
        return ab;
    }

    /** La sala cuyo nombre aparece en el encabezado del PDF («SALA LABORAL - SEDE ANEXA PUNO»); si no, la primera. */
    private Sala sala(String enPdf) {
        String n = Texto.norm(enPdf);
        return salas.findAll().stream()
                .filter(s -> !n.isEmpty() && n.contains(Texto.norm(s.getNombre())))
                .max(Comparator.comparingInt(s -> s.getNombre().length()))
                .or(salas::findFirstByOrderByIdAsc)
                .orElseThrow(() -> new IllegalStateException("No hay salas registradas."));
    }

    private Agenda agenda(Sala sala, LocalDate fecha) {
        return agendas.findBySalaIdAndFecha(sala.getId(), fecha).orElseGet(() -> {
            Agenda g = new Agenda();
            g.setSala(sala);
            g.setFecha(fecha);
            return agendas.save(g);
        });
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    private static String corto(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max);
    }

    private static String primeraMayuscula(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
