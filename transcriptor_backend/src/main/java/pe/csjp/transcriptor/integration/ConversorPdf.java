package pe.csjp.transcriptor.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import pe.csjp.transcriptor.config.AppProperties;
import pe.csjp.transcriptor.config.DirectoriosTrabajo;
import pe.csjp.transcriptor.exception.ProcesamientoException;
import pe.csjp.transcriptor.exception.ServicioNoDisponibleException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Word a PDF con LibreOffice sin interfaz. El PDF sale del mismo Word, así que ambos dicen lo mismo.
 * Una conversión a la vez: LibreOffice no admite dos procesos con el mismo perfil.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConversorPdf {

    private final AppProperties props;
    private final DirectoriosTrabajo dirs;
    private final Semaphore turno = new Semaphore(1, true);

    public byte[] convertir(byte[] docx) {
        long limite = props.acta().tiempoMaximoPdf().toMillis();
        boolean conTurno = false;
        Path dir = null;
        Process p = null;
        try {
            conTurno = turno.tryAcquire(limite, TimeUnit.MILLISECONDS);
            if (!conTurno) {
                throw new ServicioNoDisponibleException("Hay otra conversión a PDF en curso. Intenta de nuevo en un momento.");
            }
            dir = Files.createTempDirectory(dirs.temporal(), "pdf-");
            Path entrada = dir.resolve("acta.docx");
            Files.write(entrada, docx);
            Path salidaLog = dir.resolve("libreoffice.log");
            List<String> cmd = List.of(props.acta().libreoffice(),
                    "-env:UserInstallation=" + dirs.libreoffice().toUri(),
                    "--headless", "--norestore", "--nolockcheck", "--nodefault",
                    "--convert-to", "pdf", "--outdir", dir.toString(), entrada.toString());
            try {
                p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(salidaLog.toFile()).start();
            } catch (IOException e) {
                throw new ServicioNoDisponibleException("No se encontró LibreOffice («" + props.acta().libreoffice()
                        + "»). Instálalo en el servidor o indica su ruta en LIBREOFFICE. El Word sí se puede descargar.", e);
            }
            if (!p.waitFor(limite, TimeUnit.MILLISECONDS)) {
                throw new ProcesamientoException("LibreOffice superó el tiempo máximo de " + props.acta().tiempoMaximoPdf() + ".", true);
            }
            Path pdf = dir.resolve("acta.pdf");
            if (p.exitValue() != 0 || !Files.exists(pdf)) {
                String salida = Files.exists(salidaLog) ? String.join(" | ", Files.readAllLines(salidaLog, StandardCharsets.UTF_8)) : "";
                throw new ProcesamientoException("LibreOffice no generó el PDF (código " + p.exitValue() + "). " + salida, false);
            }
            return Files.readAllBytes(pdf);
        } catch (IOException e) {
            throw new ProcesamientoException("No se pudo convertir el acta a PDF.", e, true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProcesamientoException("Conversión a PDF interrumpida.", e, true);
        } finally {
            if (p != null && p.isAlive()) {
                p.destroyForcibly();
            }
            if (dir != null) {
                try {
                    FileSystemUtils.deleteRecursively(dir);
                } catch (IOException e) {
                    log.warn("No se pudo borrar {}", dir);
                }
            }
            if (conTurno) {
                turno.release();
            }
        }
    }
}
