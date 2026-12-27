package pe.csjp.transcriptor.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Mientras no haya Spring Security, la API del worker (reclamar trabajos, descargar audios, entregar
 * resultados) solo responde a llamadas del mismo equipo: con todo en el PC con GPU, el worker llama
 * a 127.0.0.1 y nadie de la red puede descargar audios por esa vía.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkerSoloLocalFilter extends OncePerRequestFilter {

    private final AppProperties props;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !props.worker().soloLocal() || !request.getRequestURI().startsWith("/api/worker/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!local(request.getRemoteAddr())) {
            log.warn("Llamada a {} desde {} rechazada: la API del worker solo atiende al mismo equipo",
                    request.getRequestURI(), request.getRemoteAddr());
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "La API del worker solo atiende llamadas del mismo equipo (app.worker.solo-local).");
            return;
        }
        chain.doFilter(request, response);
    }

    static boolean local(String direccion) {
        if (direccion == null || direccion.isBlank()) {
            return false;
        }
        try {
            // getRemoteAddr da la IP en texto: no hay consulta DNS
            return InetAddress.getByName(direccion).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
