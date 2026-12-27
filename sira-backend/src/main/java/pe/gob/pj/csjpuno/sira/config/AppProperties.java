package pe.gob.pj.csjpuno.sira.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;
import pe.gob.pj.csjpuno.sira.dominio.enums.FormatoAudio;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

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
        @DefaultValue List<String> corsOrigenes) {

    public record Subida(
            @DefaultValue("4GB") DataSize tamanoMaximo,
            @DefaultValue({"mp4", "webm", "mkv", "mov", "m4a", "mp3", "wav", "ogg", "opus", "flac"}) List<String> extensiones) {
    }

    public record Ffmpeg(
            @DefaultValue("ffmpeg") String ffmpeg,
            @DefaultValue("ffprobe") String ffprobe,
            @DefaultValue("3h") Duration tiempoMaximo) {
    }

    public record Audio(
            @DefaultValue("flac") FormatoAudio formato,
            @DefaultValue("2.0") double toleranciaDuracionSeg) {
    }

    public record Video(@DefaultValue("false") boolean conservar) {
    }

    /** tipo: local | sftp | ftp */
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
}
