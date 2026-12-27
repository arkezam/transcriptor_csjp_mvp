package pe.csjp.transcriptor.config;

import jakarta.servlet.MultipartConfigElement;
import java.io.IOException;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties props;

    /**
     * Los archivos subidos se escriben en disco desde el primer megabyte y en la misma
     * carpeta de trabajo: guardarlos es mover el archivo, no copiarlo.
     */
    @Bean
    MultipartConfigElement multipartConfigElement(DirectoriosTrabajo dirs) {
        long max = props.subida().tamanoMaximo().toBytes();
        int umbral = 1024 * 1024;
        return new MultipartConfigElement(dirs.multipart().toString(), max, max + umbral, umbral);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(props.corsOrigenes().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .exposedHeaders("Location", "Content-Disposition", "Content-Range", "Accept-Ranges", "X-Checksum-SHA256");
    }

    /**
     * Con app.front-dir, el portal compilado se sirve en el mismo puerto que la API: sin ng serve
     * ni CORS. Los controladores tienen prioridad sobre este manejador.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String dir = props.frontDir();
        if (dir == null || dir.isBlank()) {
            return;
        }
        String ubicacion = Path.of(dir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/**")
                .addResourceLocations(ubicacion.endsWith("/") ? ubicacion : ubicacion + "/")
                .resourceChain(true)
                .addResolver(new ResolutorPortal());
    }

    /** La raíz no llega al manejador de archivos (ruta vacía): se reenvía a la página del portal. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        if (props.frontDir() != null && !props.frontDir().isBlank()) {
            registry.addViewController("/").setViewName("forward:/index.html");
        }
    }

    /** Un archivo del portal si existe; las rutas de Angular (/bandeja, /audiencias/7/revision) van a index.html. */
    static class ResolutorPortal extends PathResourceResolver {
        @Override
        protected Resource getResource(String ruta, Resource ubicacion) throws IOException {
            Resource r = super.getResource(ruta, ubicacion);
            if (r != null) {
                return r;
            }
            boolean deLaApi = ruta.startsWith("api/") || ruta.startsWith("actuator") || ruta.startsWith("swagger")
                    || ruta.startsWith("v3/");
            // Un archivo que no existe («main-x.js») es 404, no la página: si no, el navegador recibe HTML
            boolean archivo = ruta.substring(ruta.lastIndexOf('/') + 1).contains(".");
            return deLaApi || archivo ? null : super.getResource("index.html", ubicacion);
        }
    }
}
