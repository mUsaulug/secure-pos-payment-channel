package ulug.musa.posclient.config;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.security.KeyStore;

@Configuration
@EnableConfigurationProperties(PosClientProperties.class)
public class WebClientConfig {

    @Bean
    public WebClient acquirerWebClient(PosClientProperties props, ResourceLoader resourceLoader) throws Exception {
        SslContext sslContext = buildSslContext(props, resourceLoader);

        HttpClient httpClient = HttpClient.create()
                .secure(ssl -> ssl.sslContext(sslContext));

        return WebClient.builder()
                .baseUrl(props.getAcquirer().getBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    private SslContext buildSslContext(PosClientProperties props, ResourceLoader resourceLoader) throws Exception {
        // KeyStore (client cert)
        Resource ksRes = resourceLoader.getResource(props.getTls().getKeyStore());
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream in = ksRes.getInputStream()) {
            keyStore.load(in, props.getTls().getKeyStorePassword().toCharArray());
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, props.getTls().getKeyStorePassword().toCharArray());

        // TrustStore (CA)
        Resource tsRes = resourceLoader.getResource(props.getTls().getTrustStore());
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        try (InputStream in = tsRes.getInputStream()) {
            trustStore.load(in, props.getTls().getTrustStorePassword().toCharArray());
        }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);

        return SslContextBuilder.forClient()
                .keyManager(kmf)
                .trustManager(tmf)
                .build();
    }
}
