package com.company.order.application.validator;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.OrderType;

public interface Ordervalidatable {

    void validate(CreateOrderCommand cmd);
    OrderType supports();

    default void requireField(String value, String fieldName, OrderType type) {
        if (value == null || value.isBlank()) {
            throw new OrderCreationException(
                   type.name() + "order requires field '" + fieldName + "'");
        }
    }
}
