package pe.csjp.transcriptor.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;
import pe.csjp.transcriptor.exception.ProcesamientoException;

/** Envuelve ffprobe y ffmpeg. El video nunca sale del servidor: al PC solo llega el audio. */
@Slf4j
@Component
@RequiredArgsConstructor
public class FfmpegConversor {

    private final AppProperties props;
    private final DirectoriosTrabajo dirs;

    public record InfoMedio(double duracionSeg, String codecAudio) {
    }

    /** Duración y códec de la primera pista de audio. Falla si el archivo no tiene audio. */
    public InfoMedio analizar(Path archivo) {
        List<String> salida = ejecutar(List.of(props.ffmpeg().ffprobe(), "-v", "error",
                "-select_streams", "a:0", "-show_entries", "stream=codec_name:format=duration",
                "-of", "default=noprint_wrappers=1", archivo.toString()), Duration.ofMinutes(2));
        String codec = null;
        Double duracion = null;
        for (String linea : salida) {
            if (linea.startsWith("codec_name=")) {
                codec = linea.substring("codec_name=".length()).trim();
            } else if (linea.startsWith("duration=")) {
                try {
                    duracion = Double.parseDouble(linea.substring("duration=".length()).trim());
                } catch (NumberFormatException ignorada) {
                    // "N/A": se informa abajo
                }
            }
        }
        if (codec == null || codec.isEmpty()) {
            throw new ProcesamientoException("El archivo no tiene pista de audio.", false);
        }
        if (duracion == null || duracion <= 0) {
            throw new ProcesamientoException("No se pudo leer la duración del archivo.", false);
        }
        return new InfoMedio(duracion, codec);
    }

    /**
     * Extrae la primera pista de audio a mono, 16 kHz. Escribe en .part y renombra al terminar:
     * un corte a la mitad nunca deja un archivo incompleto con el nombre final.
     */
    public void convertir(Path origen, Path destino, FormatoAudio formato) {
        Path tmp = destino.resolveSibling(destino.getFileName() + ".part");
        List<String> cmd = new ArrayList<>(List.of(props.ffmpeg().ffmpeg(), "-nostdin", "-hide_banner",
                "-loglevel", "error", "-y", "-i", origen.toString(),
                "-map", "0:a:0", "-vn", "-sn", "-dn", "-ac", "1", "-ar", "16000"));
        cmd.addAll(formato.argumentos());
        cmd.add(tmp.toString());
        try {
            Files.createDirectories(destino.getParent());
            ejecutar(cmd, props.ffmpeg().tiempoMaximo());
            Files.move(tmp, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo escribir el audio convertido.", e, true);
        } finally {
            borrar(tmp);
        }
    }

    private List<String> ejecutar(List<String> comando, Duration limite) {
        Path salidaLog = null;
        Process p = null;
        try {
            salidaLog = Files.createTempFile(dirs.temporal(), "ffmpeg-", ".log");
            p = new ProcessBuilder(comando).redirectErrorStream(true).redirectOutput(salidaLog.toFile()).start();
            if (!p.waitFor(limite.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new ProcesamientoException("FFmpeg superó el tiempo máximo de " + limite + ".", true);
            }
            List<String> salida = Files.readAllLines(salidaLog, StandardCharsets.UTF_8);
            if (p.exitValue() != 0) {
                String detalle = String.join(" | ", salida.subList(Math.max(0, salida.size() - 5), salida.size()));
                throw new ProcesamientoException("FFmpeg terminó con código " + p.exitValue() + ": " + detalle, false);
            }
            return salida;
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo ejecutar " + comando.get(0) + ". Verifique que FFmpeg esté instalado.", e, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProcesamientoException("Conversión interrumpida.", e, true);
        } finally {
            if (p != null && p.isAlive()) {
                p.destroyForcibly();
            }
            borrar(salidaLog);
        }
    }

    private static void borrar(Path p) {
        if (p == null) {
            return;
        }
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("No se pudo borrar {}", p);
        }
    }
}
