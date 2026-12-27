package pe.gob.pj.csjpuno.sira.servicio;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.gob.pj.csjpuno.sira.almacen.AlmacenArchivos;
import pe.gob.pj.csjpuno.sira.config.AppProperties;
import pe.gob.pj.csjpuno.sira.config.DirectoriosTrabajo;
import pe.gob.pj.csjpuno.sira.dominio.enums.FormatoAudio;
import pe.gob.pj.csjpuno.sira.error.ProcesamientoException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Convierte de a una grabación por vez: ffmpeg usa toda la CPU disponible.
 * Video de Meet (MP4: H.264 + AAC) -> audio mono 16 kHz -> almacén -> cola de transcripción.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcesadorGrabaciones {

    private static final DateTimeFormatter CARPETA = DateTimeFormatter.ofPattern("yyyy/MM/").withZone(ZoneOffset.UTC);

    private final GrabacionService servicio;
    private final ConversorAudio conversor;
    private final AlmacenArchivos almacen;
    private final AppProperties props;
    private final DirectoriosTrabajo dirs;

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
            ConversorAudio.InfoMedio original = conversor.analizar(video);
            String shaOriginal = Hashes.sha256(video);

            conversor.convertir(video, audio, formato);
            ConversorAudio.InfoMedio convertido = conversor.analizar(audio);
            double diferencia = Math.abs(convertido.duracionSeg() - original.duracionSeg());
            if (diferencia > props.audio().toleranciaDuracionSeg()) {
                throw new ProcesamientoException(String.format(
                        "El audio dura %.1f s y el original %.1f s: la conversión quedó incompleta.",
                        convertido.duracionSeg(), original.duracionSeg()), true);
            }

            String base = CARPETA.format(p.creadoEn()) + p.uuid();
            String rutaAudio = almacen.guardar(audio, base + "." + formato.extension());
            String rutaVideo = props.video().conservar() ? almacen.guardar(video, base + "-original." + p.extension()) : null;

            servicio.marcarAlmacenada(p.id(), new GrabacionService.Resultado(original.duracionSeg(), shaOriginal,
                    rutaAudio, formato, Files.size(audio), Hashes.sha256(audio), convertido.duracionSeg(), rutaVideo));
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
