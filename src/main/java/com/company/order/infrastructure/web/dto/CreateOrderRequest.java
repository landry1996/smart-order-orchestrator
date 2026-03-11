package com.company.order.infrastructure.web.dto;

import com.company.order.domain.model.Money;
import com.company.order.domain.model.OrderType;
import com.company.order.application.command.CreateOrderCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

/**
 * DTO entrant pour la création d'une commande.
 *
 * Séparation DTO / Domaine :
 *   - Ce record ne sort JAMAIS de la couche infrastructure
 *   - Il est converti en CreateOrderCommand avant d'entrer dans le domaine
 *   - Les annotations Jakarta Validation restent dans l'infrastructure
 */
public record CreateOrderRequest(

        @NotBlank(message = "customerId is required")
        String customerId,

        @NotNull(message = "type is required (PHYSICAL, DIGITAL, TOPUP)")
        OrderType type,

        @Positive(message = "amount must be positive")
        double amount,

        @NotBlank(message = "currency is required (e.g. EUR, USD)")
        String currency,

        // PHYSICAL fields
        String shippingAddress,
        String shippingCity,
        String shippingCountry,

        // DIGITAL fields
        String productKey,
        Integer licenseCount,

        // TOPUP fields
        String accountId
) {

    /**
     * Conversion du DTO vers la commande domaine.
     * Le correlationId est injecté depuis le header HTTP.
     */
    public CreateOrderCommand toCommand(String correlationId) {
        return new CreateOrderCommand(
                correlationId != null ? correlationId : UUID.randomUUID().toString(),
                customerId,
                type,
                Money.of(amount, currency),
                shippingAddress,
                shippingCity,
                shippingCountry,
                productKey,
                licenseCount,
                accountId
        );
    }
}
