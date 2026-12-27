package pe.csjp.transcriptor.entity.enums;

import java.util.List;

/** Audio de trabajo: mono, 16 kHz, que es lo que esperan Canary, Whisper y pyannote. */
public enum FormatoAudio {

    /** Sin pérdida. Aprox. 50-60 MB por hora de voz. */
    FLAC("flac", "audio/flac",
            List.of("-sample_fmt", "s16", "-c:a", "flac", "-compression_level", "8", "-f", "flac")),

    /** Con pérdida, apto para voz. 24 kbps, aprox. 11 MB por hora. */
    OPUS("ogg", "audio/ogg",
            List.of("-c:a", "libopus", "-b:a", "24k", "-application", "voip", "-f", "ogg"));

    private final String extension;
    private final String tipoContenido;
    private final List<String> argumentos;

    FormatoAudio(String extension, String tipoContenido, List<String> argumentos) {
        this.extension = extension;
        this.tipoContenido = tipoContenido;
        this.argumentos = argumentos;
    }

    public String extension() { return extension; }

    public String tipoContenido() { return tipoContenido; }

    /** Argumentos de ffmpeg para este formato. */
    public List<String> argumentos() { return argumentos; }
}
