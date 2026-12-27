package pe.csjp.transcriptor.util;

import static org.springframework.util.StringUtils.hasText;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Quién hace la operación, para la auditoría. Mientras no haya Spring Security se toma del
 * encabezado X-Usuario que envía el portal, o X-Worker para el PC con GPU. Cuando entre la
 * seguridad, solo cambia esta clase.
 */
@Component
public class UsuarioActual {

    public static final String SISTEMA = "sistema";
    public static final String ENCABEZADO_USUARIO = "X-Usuario";
    public static final String ENCABEZADO_WORKER = "X-Worker";

    public String nombre() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return SISTEMA;
        }
        HttpServletRequest req = attrs.getRequest();
        String worker = req.getHeader(ENCABEZADO_WORKER);
        if (hasText(worker)) {
            return "worker:" + limpiar(worker);
        }
        String usuario = req.getHeader(ENCABEZADO_USUARIO);
        return hasText(usuario) ? limpiar(usuario) : SISTEMA;
    }

    private static String limpiar(String s) {
        String t = s.replaceAll("\\p{Cntrl}", "").trim();
        return t.length() > 100 ? t.substring(0, 100) : t;
    }
}
