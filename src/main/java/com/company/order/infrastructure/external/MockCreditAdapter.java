package com.company.order.infrastructure.external;

import com.company.order.application.port.out.CreditPort;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.model.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ADAPTER OUTBOUND - Implementation MOCK du CreditPort.
 * Actif hors profil prod. CreditApiAdapter remplace en production.
 * Soldes en memoire par accountId. Erreur permanente si UNKNOWN-.
 */
@Component
@Profile("!prod")
public class MockCreditAdapter implements CreditPort {

    private static final Logger log = LoggerFactory.getLogger(MockCreditAdapter.class);

    private final Map<String, Money> balances = new ConcurrentHashMap<>();

    @Override
    public Mono<CreditResult> credit(String accountId, Money amount) {
        log.info("[MockCredit] Crediting accountId={} amount={}", accountId, amount);
        if (accountId != null && accountId.startsWith("UNKNOWN-")) {
            log.warn("[MockCredit] Account not found accountId={}", accountId);
            return Mono.error(new PermanentException("Account not found: " + accountId));
        }
        return Mono.delay(Duration.ofMillis(60))
                .map(__ -> {
                    String txId = "tx_" + UUID.randomUUID().toString().substring(0, 8);
                    Money previous = balances.getOrDefault(accountId, Money.zero(amount.currency()));
                    Money newBalance = previous.add(amount);
                    balances.put(accountId, newBalance);
                    log.info("[MockCredit] Credited accountId={} txId={} previousBalance={} newBalance={}",
                            accountId, txId, previous, newBalance);
                    return CreditResult.of(txId, newBalance);
                });
    }
}
