package pe.csjp.transcriptor.config;

import jakarta.servlet.MultipartConfigElement;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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
}
