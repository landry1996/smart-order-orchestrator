package com.company.order.infrastructure.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Configuration des WebClients pour les vrais adapters externes.
 *
 * Profil "prod" uniquement.
 * Hors prod, LicenseApiAdapter et CreditApiAdapter ne sont pas actifs
 * (remplacés par MockLicenseAdapter et MockCreditAdapter) donc ces
 * beans WebClient ne sont pas nécessaires et ne seront pas créés.
 */
@Configuration
@Profile("prod")
public class WebClientConfig {

    @Bean("licenseWebClient")
    public WebClient licenseWebClient(
            @Value("${external.license-api.base-url:http://localhost:8081}") String baseUrl,
            @Value("${external.license-api.connect-timeout-ms:3000}") int connectTimeout,
            @Value("${external.license-api.read-timeout-ms:5000}")    int readTimeout
    ) {
        return buildWebClient(baseUrl, connectTimeout, readTimeout);
    }

    @Bean("creditWebClient")
    public WebClient creditWebClient(
            @Value("${external.credit-api.base-url:http://localhost:8082}") String baseUrl,
            @Value("${external.credit-api.connect-timeout-ms:3000}") int connectTimeout,
            @Value("${external.credit-api.read-timeout-ms:5000}")    int readTimeout
    ) {
        return buildWebClient(baseUrl, connectTimeout, readTimeout);
    }

    private WebClient buildWebClient(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeoutMs)
                .responseTimeout(Duration.ofMillis(readTimeoutMs))
                .doOnConnected(conn ->
                        conn.addHandlerLast(new ReadTimeoutHandler(readTimeoutMs, TimeUnit.MILLISECONDS))
                            .addHandlerLast(new WriteTimeoutHandler(readTimeoutMs, TimeUnit.MILLISECONDS))
                );

        return WebClient.builder()
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
