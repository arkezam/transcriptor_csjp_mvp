package pe.csjp.transcriptor.service;

import org.springframework.web.multipart.MultipartFile;
import pe.csjp.transcriptor.dto.acta.ArchivoDescarga;
import pe.csjp.transcriptor.dto.acta.MarcadorResponse;
import pe.csjp.transcriptor.dto.acta.PlantillaResponse;

import java.util.List;

/** Plantilla Word del acta («contorno») de cada sala. */
public interface PlantillaService {

    List<PlantillaResponse> listar();

    List<MarcadorResponse> marcadores();

    /** El .docx activo de la sala. Si no hay ninguno, crea la plantilla de fábrica. */
    byte[] contenido(Long salaId);

    ArchivoDescarga descargar(Long salaId);

    /** Sube una nueva versión: debe abrir en Word y tener ${CUERPO}. */
    PlantillaResponse subir(Long salaId, MultipartFile archivo);

    /** Vuelve a la plantilla de fábrica, como una versión más. */
    PlantillaResponse restaurar(Long salaId);
}
