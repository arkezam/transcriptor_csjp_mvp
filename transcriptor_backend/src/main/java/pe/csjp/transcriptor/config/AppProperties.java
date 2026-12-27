package pe.csjp.transcriptor.config;

import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;
import pe.csjp.transcriptor.entity.enums.FormatoAudio;

/** Propiedades app.* de application.properties. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotNull Path trabajoDir,
        @DefaultValue Subida subida,
        @DefaultValue Ffmpeg ffmpeg,
        @DefaultValue Audio audio,
        @DefaultValue Video video,
        @DefaultValue Almacen almacen,
        @DefaultValue Procesador procesador,
        @DefaultValue Worker worker,
        @DefaultValue SalaPorDefecto salaPorDefecto,
        @DefaultValue Ia ia,
        @DefaultValue Acta acta,
        @DefaultValue List<String> corsOrigenes,
        String frontDir) {

    public record Subida(
            @DefaultValue("4GB") DataSize tamanoMaximo,
            @DefaultValue({"mp4", "webm", "mkv", "mov", "m4a", "mp3", "wav", "ogg", "opus", "flac"}) List<String> extensiones) {
    }

    public record Ffmpeg(
            @DefaultValue("ffmpeg") String ffmpeg,
            @DefaultValue("ffprobe") String ffprobe,
            @DefaultValue("3h") Duration tiempoMaximo) {
    }

    /** cacheVigencia: cuánto se conserva en el servidor la copia de un audio traído del SFTP para escucharlo. */
    public record Audio(
            @DefaultValue("flac") FormatoAudio formato,
            @DefaultValue("2.0") double toleranciaDuracionSeg,
            @DefaultValue("24h") Duration cacheVigencia) {
    }

    public record Video(@DefaultValue("false") boolean conservar) {
    }

    /** tipo: local | sftp */
    public record Almacen(
            @DefaultValue("local") String tipo,
            @DefaultValue("./almacen") String raiz,
            String host,
            @DefaultValue("22") int puerto,
            String usuario,
            String clave,
            String llavePrivada,
            String llaveClave,
            String knownHosts) {
    }

    public record Procesador(
            @DefaultValue("5000") long intervaloMs,
            @DefaultValue("3") int maxIntentos) {
    }

    /**
     * plazo: tiempo sin latido tras el cual el trabajo vuelve a la cola. soloLocal: /api/worker solo
     * responde a llamadas del mismo equipo (todo en el PC con GPU); false si el worker llega por WireGuard.
     */
    public record Worker(
            @DefaultValue("10m") Duration plazo,
            @DefaultValue("3") int maxIntentos,
            @DefaultValue("true") boolean soloLocal) {
    }

    /**
     * analisisAutomatico: al confirmar la última voz, encola el análisis con el LLM. Dejarlo en
     * false mientras el LLM no esté listo en el PC: la clasificación por reglas corre igual.
     */
    public record Ia(@DefaultValue("false") boolean analisisAutomatico) {
    }

    /**
     * corte: nombre de la corte en el texto fijo del acta.
     * libreoffice: ejecutable para convertir el Word a PDF (soffice en Linux, soffice.exe en Windows).
     * borrarLiteral: al validar se borra la transcripción literal (RA 000022-2025-CE-PJ). Solo se
     * pondría en false si la Sala obtiene una autorización expresa para conservarla.
     * relatorEnFemenino, secretarioEnFemenino: cómo nombra el acta esos cargos («la secretaria de Sala»,
     * «Relator de la Sala»). Por defecto, como en las actas actuales de la Sala Laboral de Puno.
     */
    public record Acta(
            @DefaultValue("Corte Superior de Justicia de Puno") String corte,
            @DefaultValue("soffice") String libreoffice,
            @DefaultValue("2m") Duration tiempoMaximoPdf,
            @DefaultValue("true") boolean borrarLiteral,
            @DefaultValue("5MB") DataSize tamanoMaximoPlantilla,
            @DefaultValue("false") boolean relatorEnFemenino,
            @DefaultValue("true") boolean secretarioEnFemenino) {
    }

    public record SalaPorDefecto(
            @DefaultValue("Sala Laboral") String nombre,
            @DefaultValue("Puno") String sede) {
    }
}
