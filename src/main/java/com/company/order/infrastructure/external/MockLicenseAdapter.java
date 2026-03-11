package com.company.order.infrastructure.external;

import com.company.order.application.port.out.LicensePort;
import com.company.order.domain.exception.PermanentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * ADAPTER OUTBOUND — Implémentation MOCK du LicensePort.
 *
 * Actif sur tous les profils SAUF "prod" (@Profile("!prod")).
 * En production, LicenseApiAdapter (WebClient vers l'API réelle) prend le relais.
 *
 * Comportement simulé :
 *   - Latence réseau fictive de 80ms (non-bloquant)
 *   - Génère des clés de licence au format "KEY-{productKey}-{index}"
 *   - Simule un refus permanent si le productKey commence par "INVALID-"
 *     (utile pour tester le chemin d'erreur sans API réelle)
 */
@Component
@Profile("!prod")
public class MockLicenseAdapter implements LicensePort {

    private static final Logger log = LoggerFactory.getLogger(MockLicenseAdapter.class);

    @Override
    public Mono<LicenseResult> activate(String productKey, int licenseCount) {
        log.info("[MockLicense] Activating productKey={} count={}", productKey, licenseCount);

        // Simulation d'un produit invalide → PermanentException (→ DLQ, pas de retry)
        if (productKey != null && productKey.startsWith("INVALID-")) {
            log.warn("[MockLicense] Product not found productKey={}", productKey);
            return Mono.error(new PermanentException(
                    "Product not found in catalog: " + productKey));
        }

        return Mono.delay(Duration.ofMillis(80))
                .map(__ -> {
                    String activationId = "act_" + UUID.randomUUID().toString().substring(0, 8);

                    List<String> keys = IntStream.range(0, licenseCount)
                            .mapToObj(i -> "KEY-" + productKey + "-" + i)
                            .toList();

                    log.info("[MockLicense] Activated activationId={} keys={}",
                            activationId, keys);
                    return LicenseResult.of(activationId, keys);
                });
    }
}
