package com.company.order.application.port.out;

import com.company.order.domain.model.Order;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Contrat pour le service de paiement.
 */
public interface PaymentPort {

    /**
     * Débite le client pour la commande donnée.
     *
     * @throws com.company.order.domain.exception.PermanentException  si carte refusée
     * @throws com.company.order.domain.exception.TransientException si timeout API
     */
    Mono<PaymentResult> charge(Order order);

    /** Résultat d'un paiement réussi. */
    record PaymentResult(String chargeId, String status) {
        public static PaymentResult success(String chargeId) {
            return new PaymentResult(chargeId, "SUCCEEDED");
        }
    }
}
