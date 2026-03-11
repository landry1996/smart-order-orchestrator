package com.company.order.application.port.out;

import com.company.order.domain.model.Money;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Crédit d'un compte client (commande TOPUP).
 *
 * Partie 2 : remplace le TODO de TopUpOrderStrategy.
 * Implémenté par : CreditApiAdapter (infrastructure/external).
 *
 * Séparé de PaymentPort car créditer un compte est une opération
 * métier distincte du débit bancaire : sources différentes, SLA différents,
 * règles de retry différentes.
 */
public interface CreditPort {

    /**
     * Crédite le compte identifié par accountId du montant donné.
     *
     * @param accountId identifiant du compte à créditer
     * @param amount    montant à ajouter (jamais négatif)
     * @return CreditResult avec le nouveau solde et l'id de transaction
     * @throws com.company.order.domain.exception.PermanentException si compte inexistant
     * @throws com.company.order.domain.exception.TransientException si service indisponible
     */
    Mono<CreditResult> credit(String accountId, Money amount);

    /**
     * Résultat d'un crédit réussi.
     *
     * @param transactionId identifiant unique de la transaction de crédit
     * @param newBalance    nouveau solde du compte après crédit
     */
    record CreditResult(String transactionId, Money newBalance) {
        public static CreditResult of(String txId, Money balance) {
            return new CreditResult(txId, balance);
        }
    }
}
