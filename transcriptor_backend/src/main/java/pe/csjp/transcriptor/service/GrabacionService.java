package pe.csjp.transcriptor.service;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.dto.ArchivoAudio;
import pe.csjp.transcriptor.dto.response.GrabacionResponse;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;

public interface GrabacionService {

    /** Grabación tomada por el procesador para convertirla. */
    record Pendiente(Long id, String uuid, Path rutaLocal, String extension, Instant creadoEn) {
    }

    /** Resultado de la conversión con FFmpeg. */
    record Conversion(double duracionOriginalSeg, String sha256Original, String rutaAudio, FormatoAudio formato,
                      long tamanoAudioBytes, String sha256Audio, double duracionAudioSeg, String rutaVideo) {
    }

    /** Guarda el video recibido y lo deja en espera de conversión. */
    GrabacionResponse registrar(Long audienciaId, MultipartFile archivo);

    GrabacionResponse obtener(String uuid);

    /** Audio en disco local, listo para enviarse. Si el almacén es SFTP, deja una copia en caché. */
    ArchivoAudio archivoAudio(String uuid);

    // ---------- usados por el procesador de grabaciones

    Optional<Pendiente> reclamarSiguiente();

    /** Audio guardado: crea el trabajo de transcripción. */
    void marcarAlmacenada(Long id, Conversion conversion);

    void marcarFallo(Long id, String mensaje, boolean reintentable);

    int liberarInterrumpidas();

    int limpiarCacheAudio();
}
