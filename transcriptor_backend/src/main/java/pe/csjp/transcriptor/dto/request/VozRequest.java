package pe.csjp.transcriptor.dto.request;

import pe.csjp.transcriptor.entity.enums.RolInterviniente;

/** Quién es la voz. indiceJuez: posición en el colegiado, solo si rol = JUEZ. */
public record VozRequest(RolInterviniente rol, Integer indiceJuez, boolean confirmada) {
}
