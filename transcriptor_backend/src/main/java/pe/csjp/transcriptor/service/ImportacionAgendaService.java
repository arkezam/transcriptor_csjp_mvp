package pe.csjp.transcriptor.service;

import pe.csjp.transcriptor.dto.response.ImportacionAgendaResponse;

import java.util.List;

/** Importa las planillas PDF que la intranet emite para cada día de vistas. */
public interface ImportacionAgendaService {

    record ArchivoPdf(String nombre, byte[] contenido) {
    }

    /**
     * Lee uno o varios PDF (programación, agenda, cuadro de vistas, relación de audiencias), junta
     * lo que traen de cada causa y crea las audiencias que faltan. En las que ya existen solo
     * completa lo vacío y anota las diferencias: no pisa lo que corrigió Relatoría.
     *
     * @param simular true para ver qué haría sin guardar nada
     */
    ImportacionAgendaResponse importar(List<ArchivoPdf> archivos, boolean simular);
}
