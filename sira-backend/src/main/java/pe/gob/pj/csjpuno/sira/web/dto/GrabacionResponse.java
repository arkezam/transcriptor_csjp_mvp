package pe.gob.pj.csjpuno.sira.web.dto;

import pe.gob.pj.csjpuno.sira.dominio.Grabacion;
import pe.gob.pj.csjpuno.sira.dominio.enums.EstadoGrabacion;
import pe.gob.pj.csjpuno.sira.dominio.enums.FormatoAudio;

import java.time.Instant;

public record GrabacionResponse(String uuid, String nombreOriginal, long tamanoBytes, EstadoGrabacion estado,
                                int intentos, String error, Double duracionOriginalSeg, FormatoAudio formatoAudio,
                                Long tamanoAudioBytes, Double duracionAudioSeg, String sha256Audio,
                                Instant recibidaEn, Instant procesadaEn) {

    public static GrabacionResponse de(Grabacion g) {
        return new GrabacionResponse(g.getUuid(), g.getNombreOriginal(), g.getTamanoBytes(), g.getEstado(),
                g.getIntentos(), g.getError(), g.getDuracionOriginalSeg(), g.getFormatoAudio(),
                g.getTamanoAudioBytes(), g.getDuracionAudioSeg(), g.getSha256Audio(),
                g.getCreadoEn(), g.getProcesadaEn());
    }
}
