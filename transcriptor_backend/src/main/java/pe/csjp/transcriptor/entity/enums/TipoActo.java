package pe.csjp.transcriptor.entity.enums;

import static pe.csjp.transcriptor.entity.enums.SeccionActa.ACREDITACION;
import static pe.csjp.transcriptor.entity.enums.SeccionActa.APELACION;
import static pe.csjp.transcriptor.entity.enums.SeccionActa.EMISION;
import static pe.csjp.transcriptor.entity.enums.SeccionActa.INCIDENCIAS;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.BREVE;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.FORMULA;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.FUERA;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.INFORME;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.OFICIAL;
import static pe.csjp.transcriptor.entity.enums.TipoRedaccion.RESUMEN;

/**
 * Lista cerrada de actos de la vista de la causa (la misma del prototipo SIRA).
 * El LLM solo puede elegir uno de estos valores.
 */
public enum TipoActo implements ConEtiqueta {

    PEDIR_ACREDITACION("Dispone acreditación", FORMULA, ACREDITACION, false, false),
    ACREDITACION_PARTE("Acreditación de abogado o parte", FUERA, ACREDITACION, false, false),
    PEDIR_NOTIFICACION("Pide informe de notificación", FORMULA, ACREDITACION, false, true),
    INFORME_NOTIFICACION("Informe de notificación", INFORME, ACREDITACION, false, true),
    CONTINUAR_AUDIENCIA("Continúa con la parte asistente", FORMULA, ACREDITACION, false, false),
    PEDIR_INCIDENTES("Pide informe de incidentes", FORMULA, INCIDENCIAS, false, false),
    INFORME_INCIDENTE("Informe de incidente", INFORME, INCIDENCIAS, false, false),
    RESOLUCION("Emite resolución", OFICIAL, INCIDENCIAS, false, false),
    CONCEDER_PALABRA("Concede la palabra", FORMULA, null, false, true),
    TRASLADO("Confiere traslado", FORMULA, null, false, true),
    ARGUMENTO("Argumento o sustentación", RESUMEN, null, false, false),
    REPLICA("Réplica", RESUMEN, null, false, false),
    DUPLICA("Dúplica", RESUMEN, null, false, false),
    PREGUNTAR_MAGISTRADOS("Consulta a los magistrados", FORMULA, null, false, false),
    RESPUESTA_JUEZ("Juez sin preguntas", BREVE, null, false, false),
    PREGUNTA_JUEZ("Pregunta de juez", RESUMEN, null, false, false),
    RESPUESTA("Respuesta a pregunta", RESUMEN, null, false, false),
    PEDIR_APELACION("Pide informe de resolución apelada", FORMULA, APELACION, false, false),
    INFORME_APELACION("Informe de resolución apelada", INFORME, APELACION, false, false),
    DIFERIR_FALLO("Difiere el fallo", FORMULA, EMISION, true, false),
    AUTORIZA_CASILLA("Autoriza casilla electrónica", BREVE, EMISION, false, false),
    DISPOSICION("Dispone forma de notificación", FORMULA, EMISION, true, false),
    INSTALACION("Instalación (va en el contorno)", FUERA, null, false, false),
    CIERRE("Cierre (va en el contorno)", FUERA, null, false, false),
    OMITIR("Omitir del acta", FUERA, null, false, false),
    NO_TRANSCRIBIBLE("No transcribible", FUERA, null, false, false),
    SIN_CLASIFICAR("Sin clasificar", FUERA, null, false, false);

    private final String etiqueta;
    private final TipoRedaccion tipoRedaccion;
    private final SeccionActa seccionPorDefecto;
    private final boolean requiereConfirmacion;
    private final boolean requiereDestino;

    TipoActo(String etiqueta, TipoRedaccion tipoRedaccion, SeccionActa seccionPorDefecto,
             boolean requiereConfirmacion, boolean requiereDestino) {
        this.etiqueta = etiqueta;
        this.tipoRedaccion = tipoRedaccion;
        this.seccionPorDefecto = seccionPorDefecto;
        this.requiereConfirmacion = requiereConfirmacion;
        this.requiereDestino = requiereDestino;
    }

    @Override
    public String getEtiqueta() { return etiqueta; }

    public TipoRedaccion getTipoRedaccion() { return tipoRedaccion; }

    /** null: la sección depende del momento de la audiencia y la elige Relatoría o el LLM. */
    public SeccionActa getSeccionPorDefecto() { return seccionPorDefecto; }

    /** Actos con efecto procesal: Relatoría debe confirmar el texto. */
    public boolean isRequiereConfirmacion() { return requiereConfirmacion; }

    /** Hay que indicar a qué parte se refiere (demandante o demandado). */
    public boolean isRequiereDestino() { return requiereDestino; }

    public boolean entraEnActa() { return tipoRedaccion != FUERA; }
}
