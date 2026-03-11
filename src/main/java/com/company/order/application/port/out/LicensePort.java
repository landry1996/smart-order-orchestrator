package com.company.order.application.port.out;

import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Activation de licences logicielles.
 *
 * Partie 2 : remplace le TODO de DigitalOrderStrategy.
 * Implémenté par : LicenseApiAdapter (infrastructure/external).
 *
 * Le domaine ne sait rien de l'API distante derrière ce port.
 */
public interface LicensePort {

    /**
     * Active un certain nombre de licences pour un produit donné.
     *
     * @param productKey   identifiant du produit dans le catalogue licences
     * @param licenseCount nombre de licences à activer
     * @return LicenseResult contenant les clés d'activation générées
     * @throws com.company.order.domain.exception.PermanentException si produit inconnu
     * @throws com.company.order.domain.exception.TransientException si service indisponible
     */
    Mono<LicenseResult> activate(String productKey, int licenseCount);

    /**
     * Résultat d'une activation réussie.
     *
     * @param activationId  identifiant unique de la transaction d'activation
     * @param licenseKeys   clés de licence générées (taille == licenseCount)
     */
    record LicenseResult(String activationId, java.util.List<String> licenseKeys) {
        public static LicenseResult of(String activationId, java.util.List<String> keys) {
            return new LicenseResult(activationId, keys);
        }
    }
}
