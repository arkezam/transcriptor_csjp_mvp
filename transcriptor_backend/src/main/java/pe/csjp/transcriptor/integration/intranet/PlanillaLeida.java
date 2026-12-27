package pe.csjp.transcriptor.integration.intranet;

import pe.csjp.transcriptor.entity.enums.LadoProcesal;
import pe.csjp.transcriptor.entity.enums.TipoRepresentante;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Lo que se pudo leer de un PDF de la intranet, tal como viene impreso (mayúsculas, apellidos
 * primero). El arreglo de nombres y textos se hace después, al importar.
 *
 * @param colegiado nombres en orden natural (presidente, primer y segundo integrante) cuando el PDF
 *                  los trae así (cuadro de vistas, relación de audiencias); vacío si no
 * @param relator   nombre del relator en orden natural, si el PDF lo trae así
 */
public record PlanillaLeida(TipoPlanilla tipo, String sala, List<LocalDate> fechas, List<String> colegiado,
                            String relator, List<Causa> causas) {

    public enum TipoPlanilla {
        PROGRAMACION("Programación de vistas de la causa"),
        AGENDA("Agenda"),
        CUADRO("Cuadro de vistas de la causa"),
        RELACION("Relación de audiencias programadas");

        private final String etiqueta;

        TipoPlanilla(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String getEtiqueta() {
            return etiqueta;
        }
    }

    /**
     * Una causa de la planilla. Lo que esa planilla no trae queda en null (o lista vacía).
     *
     * @param colegiado           como lo imprime la programación: «APELLIDOS NOMBRES», presidente primero
     * @param abogadosCompletos   true si la planilla lista a todos los abogados (agenda); la programación
     *                            solo deja separar al primero de cada parte
     * @param otrosAbogados       texto de los demás abogados que no se pudo separar (programación)
     */
    public record Causa(LocalDate fecha, Integer orden, LocalTime hora, String expediente,
                        String materia, String proceso, String procedencia, String resolucionApelada,
                        List<String> colegiado, String relator, String secretario,
                        List<Parte> demandantes, List<Parte> demandados, List<Abogado> abogados,
                        boolean abogadosCompletos, String otrosAbogados,
                        Boolean apelaDemandante, Boolean apelaDemandado, Boolean informeOral) {
    }

    public record Parte(String nombre, String documento, String domicilio) {
    }

    public record Abogado(LadoProcesal lado, TipoRepresentante tipo, String nombre, String colegiatura,
                          String casillaElectronica, String casillaJudicial) {
    }
}
