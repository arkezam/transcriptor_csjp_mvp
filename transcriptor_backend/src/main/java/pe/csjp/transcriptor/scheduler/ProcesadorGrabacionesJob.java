package pe.csjp.transcriptor.scheduler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.integration.FfmpegConversor;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.service.GrabacionService;
import pe.csjp.transcriptor.util.HashUtil;

/**
 * Convierte una grabación por vez (FFmpeg usa toda la CPU disponible):
 * video de Meet → audio mono 16 kHz → almacén → cola de transcripción.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcesadorGrabacionesJob {

    private static final DateTimeFormatter CARPETA = DateTimeFormatter.ofPattern("yyyy/MM/").withZone(ZoneOffset.UTC);

    private final GrabacionService servicio;
    private final FfmpegConversor conversor;
    private final AlmacenArchivos almacen;
    private final AppProperties props;
    private final DirectoriosTrabajo dirs;

    /** Si el servidor se reinició a mitad de una conversión, la grabación vuelve a la cola. */
    @EventListener(ApplicationReadyEvent.class)
    public void recuperarInterrumpidas() {
        int n = servicio.liberarInterrumpidas();
        if (n > 0) {
            log.warn("{} grabaciones interrumpidas por un reinicio vuelven a la cola", n);
        }
    }

    @Scheduled(fixedDelayString = "${app.procesador.intervalo-ms:5000}")
    public void ejecutar() {
        servicio.reclamarSiguiente().ifPresent(this::procesar);
    }

    void procesar(GrabacionService.Pendiente p) {
        FormatoAudio formato = props.audio().formato();
        Path video = p.rutaLocal();
        Path audio = dirs.audio().resolve(p.uuid() + "." + formato.extension());
        long inicio = System.nanoTime();
        try {
            if (!Files.exists(video)) {
                throw new ProcesamientoException("El archivo recibido ya no está en el servidor.", false);
            }
            FfmpegConversor.InfoMedio original = conversor.analizar(video);
            String shaOriginal = HashUtil.sha256(video);

            conversor.convertir(video, audio, formato);
            FfmpegConversor.InfoMedio convertido = conversor.analizar(audio);
            // Segundo control del audio incompleto: la conversión debe durar lo mismo que el original
            if (Math.abs(convertido.duracionSeg() - original.duracionSeg()) > props.audio().toleranciaDuracionSeg()) {
                throw new ProcesamientoException(String.format(
                        "El audio dura %.1f s y el original %.1f s: la conversión quedó incompleta.",
                        convertido.duracionSeg(), original.duracionSeg()), true);
            }

            String base = CARPETA.format(p.creadoEn()) + p.uuid();
            String rutaAudio = almacen.guardar(audio, base + "." + formato.extension());
            String rutaVideo = props.video().conservar() ? almacen.guardar(video, base + "-original." + p.extension()) : null;

            servicio.marcarAlmacenada(p.id(), new GrabacionService.Conversion(original.duracionSeg(), shaOriginal,
                    rutaAudio, formato, Files.size(audio), HashUtil.sha256(audio), convertido.duracionSeg(), rutaVideo));
            borrar(video);
            log.info("Grabación {} lista: {} s de audio en {} s", p.uuid(),
                    Math.round(convertido.duracionSeg()), (System.nanoTime() - inicio) / 1_000_000_000);
        } catch (Exception e) {
            boolean reintentable = !(e instanceof ProcesamientoException pe) || pe.isReintentable();
            log.error("Falló la grabación {} (reintentable: {})", p.uuid(), reintentable, e);
            servicio.marcarFallo(p.id(), e.getMessage(), reintentable);
        } finally {
            borrar(audio);
        }
    }

    private static void borrar(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("No se pudo borrar {}", p);
        }
    }
}
