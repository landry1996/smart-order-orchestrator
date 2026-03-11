package com.company.order.domain.model;

/**
 * Types de commandes supportés par le système.
 * Chaque type suit un workflow de traitement différent.
 */
public enum OrderType {

    /** Produit physique nécessitant une livraison. */
    PHYSICAL,

    /** Licence ou produit numérique (activation immédiate). */
    DIGITAL,

    /** Recharge de crédit sur un compte. */
    TOPUP
}
