package pe.csjp.transcriptor.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Resultado de importar las planillas PDF de la intranet.
 *
 * @param simulada true si solo se mostró lo que haría (nada quedó guardado)
 * @param avisos   lo que falta o no se pudo leer, para todo el lote
 */
public record ImportacionAgendaResponse(
        boolean simulada,
        String sala,
        List<ArchivoLeido> archivos,
        int creadas,
        int actualizadas,
        int sinCambios,
        int omitidas,
        List<CausaImportada> causas,
        List<String> avisos) {

    /** tipo null: el PDF no es una planilla conocida (error dice por qué). */
    public record ArchivoLeido(String nombre, String tipo, int causas, String error) {
    }

    public enum Accion { CREADA, ACTUALIZADA, SIN_CAMBIOS, OMITIDA }

    /** audienciaId null en una simulación de una audiencia nueva. */
    public record CausaImportada(Long audienciaId, Integer orden, String expediente, LocalDateTime fechaHora,
                                 Accion accion, List<String> cambios, List<String> avisos) {
    }
}
