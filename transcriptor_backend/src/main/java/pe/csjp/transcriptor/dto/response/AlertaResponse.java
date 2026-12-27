package pe.csjp.transcriptor.dto.response;

/**
 * Control antes de validar el acta. BLOQUEA impide validar; REVISAR se puede marcar como revisada.
 * destino indica dónde corregirlo en el portal.
 */
public record AlertaResponse(String clave, Nivel nivel, String titulo, String detalle, Destino destino, boolean revisada) {

    public enum Nivel { BLOQUEA, REVISAR }

    public enum Vista { EXPEDIENTE, REVISION, ACTA }

    /** intervencionId, vozId y campo son opcionales. */
    public record Destino(Vista vista, Long intervencionId, Long vozId, String campo) {

        public static Destino a(Vista vista) {
            return new Destino(vista, null, null, null);
        }
    }
}
