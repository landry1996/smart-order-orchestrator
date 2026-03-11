package com.company.order.infrastructure.external;

import com.company.order.application.port.out.LicensePort;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import org.springframework.context.annotation.Profile;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * ADAPTER OUTBOUND — Implémente LicensePort via WebClient.
 * Résilience :
 *   @CircuitBreaker : ouvre après 5 échecs sur 10 appels (50%)
 *   @Retry          : 3 tentatives avec backoff exponentiel (défini dans application.yml)
 * La qualification des erreurs est cruciale :
 *   4xx → PermanentException (pas de retry)
 *   5xx / timeout → TransientException (retry + circuit breaker)
 *
 * Profil "prod" uniquement — en dev/test, MockLicenseAdapter prend le relais.
 */
@Component
@Profile("prod")
public class LicenseApiAdapter implements LicensePort {

    private static final Logger log = LoggerFactory.getLogger(LicenseApiAdapter.class);

    private final WebClient licenseWebClient;

    public LicenseApiAdapter(WebClient licenseWebClient) {
        this.licenseWebClient = licenseWebClient;
    }

    @Override
    @CircuitBreaker(name = "licenseApi", fallbackMethod = "licenseFallback")
    @Retry(name = "licenseApi")
    public Mono<LicenseResult> activate(String productKey, int licenseCount) {
        log.info("[LicenseApi] Activating productKey={} count={}", productKey, licenseCount);

        return licenseWebClient.post()
                .uri("/licenses/activate")
                .bodyValue(new ActivationRequest(productKey, licenseCount))
                .retrieve()
                .bodyToMono(ActivationResponse.class)
                .map(resp -> LicenseResult.of(resp.activationId(), resp.licenseKeys()))
                .doOnSuccess(r -> log.info(
                        "[LicenseApi] Activated activationId={} keys={}",
                        r.activationId(), r.licenseKeys().size()
                ))
                .onErrorMap(WebClientResponseException.class, ex -> {
                    if (ex.getStatusCode().is4xxClientError()) {
                        return new PermanentException(
                                "License activation refused for productKey=" + productKey
                                + " status=" + ex.getStatusCode());
                    }
                    return new TransientException("License API error: " + ex.getMessage(), ex);
                })
                .onErrorMap(e -> !(e instanceof PermanentException || e instanceof TransientException),
                        e -> new TransientException("License API unreachable: " + e.getMessage(), e));
    }

    /**
     * Fallback Resilience4j — appelé quand le circuit breaker est OUVERT.
     * Toujours une TransientException : le circuit se refermera plus tard.
     */
    @SuppressWarnings("unused")
    private Mono<LicenseResult> licenseFallback(String productKey, int licenseCount, Throwable t) {
        log.warn("[LicenseApi] Circuit OPEN, fallback productKey={} cause={}", productKey, t.getMessage());
        return Mono.error(new TransientException(
                "License API circuit open, retry later. productKey=" + productKey));
    }

    // ── DTOs HTTP internes — jamais exposés hors de cette classe ─────────────

    record ActivationRequest(String productKey, int licenseCount) {}

    record ActivationResponse(String activationId, List<String> licenseKeys) {}
}
