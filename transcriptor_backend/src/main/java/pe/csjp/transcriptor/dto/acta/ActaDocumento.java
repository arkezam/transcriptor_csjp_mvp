package pe.csjp.transcriptor.dto.acta;

import pe.csjp.transcriptor.entity.enums.OrigenTexto;

import java.util.List;

/**
 * El acta armada, con todo el texto ya resuelto. Lo mismo sirve para la vista previa del portal,
 * para el Word y para guardar una versión: una versión validada se vuelve a imprimir igual aunque
 * después cambien las reglas o se haya borrado el literal.
 *
 * @param borrador   true mientras no esté validada: el Word lleva la marca de borrador
 * @param titulo     una o dos líneas centradas
 * @param tabla      EXPEDIENTE, DEMANDANTE, DEMANDADO…; valor null = falta
 * @param jueces     un párrafo por integrante del colegiado
 * @param notaPie    nota al pie de «Jueces Superiores» (licencias, integración del colegiado)
 */
public record ActaDocumento(
        boolean borrador,
        String expediente,
        String sala,
        String sede,
        String corte,
        String fecha,
        List<String> titulo,
        List<Dato> tabla,
        List<Trozo> apertura,
        List<List<Trozo>> jueces,
        List<List<Trozo>> parrafos,
        List<Seccion> secciones,
        List<Trozo> cierre,
        String notaPie) {

    /** De dónde sale cada dato: el portal puede colorearlo para revisar el contorno. NOTA: llamada a la nota al pie. */
    public enum Origen { FIJO, EXPEDIENTE, MANUAL, NOTA }

    /** texto null: falta el dato y se imprime una línea para llenarlo. */
    public record Trozo(String texto, Origen origen, boolean negrita) {
        public static Trozo fijo(String t) {
            return new Trozo(t, Origen.FIJO, false);
        }

        public static Trozo fijoNegrita(String t) {
            return new Trozo(t, Origen.FIJO, true);
        }

        public static Trozo expediente(String t, boolean negrita) {
            return new Trozo(vacioANull(t), Origen.EXPEDIENTE, negrita);
        }

        public static Trozo manual(String t) {
            return new Trozo(vacioANull(t), Origen.MANUAL, false);
        }

        /** Llamada a la nota al pie: en el Word es una nota al pie real. */
        public static Trozo nota() {
            return new Trozo("1", Origen.NOTA, false);
        }

        private static String vacioANull(String t) {
            return t == null || t.isBlank() ? null : t;
        }
    }

    public record Dato(String etiqueta, String valor) {
    }

    public record Seccion(String titulo, List<Fila> filas) {
    }

    /**
     * Una intervención (tiempo «mm:ss», quien, párrafos) o el bloque de acreditación de una parte presente (parte, datos).
     *
     * @param origen de dónde salió el texto; null si falta redactar
     */
    public record Fila(Long intervencionId, String tiempo, String quien, List<String> parrafos, OrigenTexto origen,
                       String parte, List<Dato> datos) {

        public static Fila intervencion(Long id, String tiempo, String quien, List<String> parrafos, OrigenTexto origen) {
            return new Fila(id, tiempo, quien, parrafos, origen, null, null);
        }

        public static Fila parte(String parte, List<Dato> datos) {
            return new Fila(null, null, null, null, null, parte, datos);
        }

        public boolean esParte() {
            return parte != null;
        }
    }
}
