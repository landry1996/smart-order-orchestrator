package com.company.order.application.validator;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.OrderType;
import org.springframework.stereotype.Component;

@Component
public class PhysicalOrderValidator implements Ordervalidatable{

    @Override
    public OrderType supports() {
        return OrderType.PHYSICAL;
    }

    @Override
    public void validate(CreateOrderCommand cmd) {
        requireField(cmd.shippingAddress(), "shippingAddress",supports());
        requireField(cmd.shippingCity(),    "shippingCity",supports());
        requireField(cmd.shippingCountry(), "shippingCountry",supports());
    }



}
