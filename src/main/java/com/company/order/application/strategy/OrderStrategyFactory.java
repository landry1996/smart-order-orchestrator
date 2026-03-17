package com.company.order.application.strategy;

import com.company.order.application.validator.DigitalOrderValidator;
import com.company.order.domain.model.OrderType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * FACTORY PATTERN — Sélectionne dynamiquement la bonne stratégie.
 */
@Component
public class OrderStrategyFactory {

    private final Map<OrderType, OrderProcessingStrategy> strategies;

    /**
     * Spring injecte ici la liste de TOUS les @Component
     * qui implémentent OrderProcessingStrategy.
     */
    public OrderStrategyFactory(List<OrderProcessingStrategy> strategyList) {
        this.strategies = strategyList.stream()
                .collect(Collectors.toMap(
                        OrderProcessingStrategy::supportedType,
                        Function.identity()
                ));

        Logger log = Logger.getLogger(OrderStrategyFactory.class.getName());
        log.info("OrderStrategyFactory initialized with " + strategies.size() + " strategies: " + strategies.keySet());

        // Fail-fast : vérification au démarrage de l'application
        for (OrderType type : OrderType.values()) {
            if (!strategies.containsKey(type)) {
                throw new IllegalStateException(
                        "No strategy registered for OrderType: " + type +
                        ". Add a @Component implementing OrderProcessingStrategy."
                );
            }
        }
    }

    /**
     * Retourne la stratégie pour le type donné.
     *
     * @throws IllegalArgumentException si le type est inconnu (ne devrait pas arriver
     *                                   grâce au fail-fast du constructeur)
     */
    public OrderProcessingStrategy getStrategy(OrderType type) {
        OrderProcessingStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new IllegalArgumentException("No strategy for OrderType: " + type);
        }
        return strategy;
    }
}
