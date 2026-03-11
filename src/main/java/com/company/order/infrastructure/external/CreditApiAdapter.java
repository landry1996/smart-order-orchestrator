package com.company.order.infrastructure.external;

import com.company.order.application.port.out.CreditPort;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import com.company.order.domain.model.Money;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

/**
 * ADAPTER OUTBOUND — Implémente CreditPort via WebClient.
 * Résilience :
 *   @CircuitBreaker + @Retry identiques à LicenseApiAdapter.
 *   Configuration séparée dans application.yml (SLA différents).
 *
 * Profil "prod" uniquement — en dev/test, MockCreditAdapter prend le relais.
 */
@Component
@Profile("prod")
public class CreditApiAdapter implements CreditPort {

    private static final Logger log = LoggerFactory.getLogger(CreditApiAdapter.class);

    private final WebClient creditWebClient;

    public CreditApiAdapter(WebClient creditWebClient) {
        this.creditWebClient = creditWebClient;
    }

    @Override
    @CircuitBreaker(name = "creditApi", fallbackMethod = "creditFallback")
    @Retry(name = "creditApi")
    public Mono<CreditResult> credit(String accountId, Money amount) {
        log.info("[CreditApi] Crediting accountId={} amount={}", accountId, amount);

        return creditWebClient.post()
                .uri("/accounts/{id}/credit", accountId)
                .bodyValue(new CreditRequest(amount.amount(), amount.currency()))
                .retrieve()
                .bodyToMono(CreditResponse.class)
                .map(resp -> CreditResult.of(
                        resp.transactionId(),
                        Money.of(resp.newBalance().doubleValue(), resp.currency())
                ))
                .doOnSuccess(r -> log.info(
                        "[CreditApi] Credited txId={} newBalance={}",
                        r.transactionId(), r.newBalance()
                ))
                .onErrorMap(WebClientResponseException.class, ex -> {
                    if (ex.getStatusCode().is4xxClientError()) {
                        return new PermanentException(
                                "Credit refused for accountId=" + accountId
                                + " status=" + ex.getStatusCode());
                    }
                    return new TransientException("Credit API error: " + ex.getMessage(), ex);
                })
                .onErrorMap(e -> !(e instanceof PermanentException || e instanceof TransientException),
                        e -> new TransientException("Credit API unreachable: " + e.getMessage(), e));
    }

    @SuppressWarnings("unused")
    private Mono<CreditResult> creditFallback(String accountId, Money amount, Throwable t) {
        log.warn("[CreditApi] Circuit OPEN, fallback accountId={} cause={}", accountId, t.getMessage());
        return Mono.error(new TransientException(
                "Credit API circuit open, retry later. accountId=" + accountId));
    }

    record CreditRequest(BigDecimal amount, String currency) {}
    record CreditResponse(String transactionId, BigDecimal newBalance, String currency) {}
}
