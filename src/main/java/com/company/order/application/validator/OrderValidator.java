package com.company.order.application.validator;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.model.OrderType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Validateur des règles métier spécifiques à chaque type de commande.
 * Appelé par CreateOrderService AVANT la construction de l'entité Order,
 * garantissant qu'aucun Order invalide n'entre dans le domaine.
 * Choix architectural : placé dans APPLICATION (pas DOMAIN) car il
 * dépend de CreateOrderCommand, qui est un objet applicatif.
 */
@Component
public class OrderValidator {

     private final Map<OrderType, Ordervalidatable> validators;

    public OrderValidator(List<Ordervalidatable> validatorLists) {
        this.validators = validatorLists.stream()
                .collect(Collectors.toMap(Ordervalidatable::supports, Function.identity()));

        for(OrderType type : OrderType.values()) {
            if(!validators.containsKey(type)) {
                throw new IllegalStateException(
                        "No Validator register for OrderType " + type.name() +
                                ". Add a implementation of OrderValidatable.supports() = " + type
                );
            }
        }

        Logger log = Logger.getLogger(OrderValidator.class.getName());
        log.info("OrderValidator has been initialized with " + validators.size() + " validators: " + validators.keySet());
    }




    /**
     * Valide une commande selon son type.
     * Lance OrderCreationException (PermanentException) en cas d'échec.
     */

    public void validate(CreateOrderCommand cmd) {
    Ordervalidatable validator = validators.get(cmd.type());
    if(validator == null) {
        throw new IllegalStateException(
                "No validator found for type OrderType: " + cmd.type()
        );
    }
    validator.validate(cmd);
    }

}
