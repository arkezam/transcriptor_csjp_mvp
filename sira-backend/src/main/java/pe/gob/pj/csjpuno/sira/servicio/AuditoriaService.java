package pe.gob.pj.csjpuno.sira.servicio;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.pj.csjpuno.sira.dominio.RegistroAuditoria;
import pe.gob.pj.csjpuno.sira.repositorio.RegistroAuditoriaRepository;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    /** Sin seguridad todavía: se reemplaza por el usuario autenticado. */
    private static final String USUARIO_SISTEMA = "sistema";

    private final RegistroAuditoriaRepository repositorio;

    @Transactional
    public void registrar(String accion, String entidad, Long entidadId, String detalle) {
        RegistroAuditoria r = new RegistroAuditoria();
        r.setUsuario(USUARIO_SISTEMA);
        r.setAccion(accion);
        r.setEntidad(entidad);
        r.setEntidadId(entidadId);
        r.setDetalle(detalle == null || detalle.length() <= 2000 ? detalle : detalle.substring(0, 2000));
        repositorio.save(r);
    }
}
