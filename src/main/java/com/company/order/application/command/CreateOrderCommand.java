package com.company.order.application.command;

import com.company.order.domain.model.Money;
import com.company.order.domain.model.OrderType;

import java.util.Objects;
import java.util.UUID;

/**
 * Commande (Command Pattern) pour créer une commande.
 */
public record CreateOrderCommand(
        String correlationId,
        String customerId,
        OrderType type,
        Money amount,
        // Champs optionnels selon le type (MVP : on garde simple)
        String shippingAddress,
        String shippingCity,
        String shippingCountry,
        String productKey,
        Integer licenseCount,
        String accountId
) {

    /** Validation à la construction. */
    public CreateOrderCommand {
        Objects.requireNonNull(customerId, "customerId is required");
        Objects.requireNonNull(type, "type is required");
        Objects.requireNonNull(amount, "amount is required");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
    }

    /** Factory method pour commande PHYSICAL. */
    public static CreateOrderCommand forPhysical(
            String customerId, Money amount,
            String address, String city, String country) {
        return new CreateOrderCommand(
                UUID.randomUUID().toString(),
                customerId, OrderType.PHYSICAL, amount,
                address, city, country,
                null, null, null
        );
    }

    /** Factory method pour commande DIGITAL. */
    public static CreateOrderCommand forDigital(
            String customerId, Money amount,
            String productKey, int licenseCount) {
        return new CreateOrderCommand(
                UUID.randomUUID().toString(),
                customerId, OrderType.DIGITAL, amount,
                null, null, null,
                productKey, licenseCount, null
        );
    }

    /** Factory method pour commande TOPUP. */
    public static CreateOrderCommand forTopUp(
            String customerId, Money amount,
            String accountId) {
        return new CreateOrderCommand(
                UUID.randomUUID().toString(),
                customerId, OrderType.TOPUP, amount,
                null, null, null,
                null, null, accountId
        );
    }
}
