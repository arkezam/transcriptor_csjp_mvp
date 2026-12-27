package pe.csjp.transcriptor.service;

import pe.csjp.transcriptor.entity.Audiencia;

public interface ClasificacionService {

    /**
     * Clasifica por reglas lo que Relatoría no clasificó a mano, marca la audiencia como clasificada
     * y la deja por revisar. Sobrescribe la clasificación anterior de la IA en lo no manual.
     */
    void clasificarPorReglas(Audiencia audiencia);

    boolean vocesConfirmadas(Long audienciaId);
}
