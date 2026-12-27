package pe.csjp.transcriptor.config;

import static org.springframework.util.StringUtils.hasText;

import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;
import org.apache.sshd.sftp.client.SftpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.integration.file.remote.session.CachingSessionFactory;
import org.springframework.integration.sftp.session.DefaultSftpSessionFactory;
import org.springframework.integration.sftp.session.SftpRemoteFileTemplate;
import pe.csjp.transcriptor.integration.almacen.AlmacenArchivos;
import pe.csjp.transcriptor.integration.almacen.AlmacenLocal;
import pe.csjp.transcriptor.integration.almacen.AlmacenSftp;

/** Elige el almacén de audios según app.almacen.tipo. */
@Slf4j
@Configuration
public class AlmacenConfig {

    private static final String TIPO = "app.almacen.tipo";

    @Bean
    @ConditionalOnProperty(name = TIPO, havingValue = "local", matchIfMissing = true)
    AlmacenArchivos almacenLocal(AppProperties props) {
        log.info("Almacén local en {}", Path.of(props.almacen().raiz()).toAbsolutePath());
        return new AlmacenLocal(Path.of(props.almacen().raiz()));
    }

    @Bean
    @ConditionalOnProperty(name = TIPO, havingValue = "sftp")
    SftpRemoteFileTemplate plantillaSftp(AppProperties props) {
        AppProperties.Almacen a = props.almacen();
        DefaultSftpSessionFactory f = new DefaultSftpSessionFactory(false);
        f.setHost(a.host());
        f.setPort(a.puerto());
        f.setUser(a.usuario());
        if (hasText(a.llavePrivada())) {
            f.setPrivateKey(new FileSystemResource(a.llavePrivada()));
            if (hasText(a.llaveClave())) {
                f.setPrivateKeyPassphrase(a.llaveClave());
            }
        } else {
            f.setPassword(a.clave());
        }
        if (hasText(a.knownHosts())) {
            f.setKnownHostsResource(new FileSystemResource(a.knownHosts()));
            f.setAllowUnknownKeys(false);
        } else {
            log.warn("ALMACEN_KNOWN_HOSTS vacío: se acepta cualquier servidor SFTP. Úselo solo en desarrollo.");
            f.setAllowUnknownKeys(true);
        }
        return new SftpRemoteFileTemplate(new CachingSessionFactory<SftpClient.DirEntry>(f, 4));
    }

    @Bean
    @ConditionalOnProperty(name = TIPO, havingValue = "sftp")
    AlmacenArchivos almacenSftp(SftpRemoteFileTemplate plantilla, AppProperties props) {
        log.info("Almacén SFTP en {}:{} {}", props.almacen().host(), props.almacen().puerto(), props.almacen().raiz());
        return new AlmacenSftp(plantilla, props.almacen().raiz());
    }
}
