package pe.csjp.transcriptor.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.csjp.transcriptor.entity.RegistroAuditoria;
import pe.csjp.transcriptor.repository.RegistroAuditoriaRepository;
import pe.csjp.transcriptor.service.AuditoriaService;
import pe.csjp.transcriptor.util.UsuarioActual;

@Service
@RequiredArgsConstructor
public class AuditoriaServiceImpl implements AuditoriaService {

    private static final int MAX_DETALLE = 2000;

    private final RegistroAuditoriaRepository repositorio;
    private final UsuarioActual usuarioActual;

    @Override
    @Transactional
    public void registrar(String accion, String entidad, Long entidadId, String detalle) {
        RegistroAuditoria r = new RegistroAuditoria();
        r.setUsuario(usuarioActual.nombre());
        r.setAccion(accion);
        r.setEntidad(entidad);
        r.setEntidadId(entidadId);
        r.setDetalle(detalle == null || detalle.length() <= MAX_DETALLE ? detalle : detalle.substring(0, MAX_DETALLE));
        repositorio.save(r);
    }
}
