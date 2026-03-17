package com.company.order.application.validator;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.OrderType;
import org.springframework.stereotype.Component;

@Component
public class DigitalOrderValidator implements Ordervalidatable{

    private static final int   LICENSE_MAX = 100;
    private static final int   LICENSE_MIN = 1;

    @Override
    public OrderType supports() {
        return OrderType.DIGITAL;
    }

    @Override
    public void validate(CreateOrderCommand cmd) {
        if (cmd.licenseCount() == null || cmd.productKey().isBlank()) {
            throw new OrderCreationException("DIGITAL order requires fields 'productKey'");
        }

        int count = cmd.licenseCount();

        if (count < LICENSE_MIN) {
            throw new OrderCreationException(
                    "DIGITAL order licenseCount must be at least " + LICENSE_MIN + ", got: " + count);
        }
        if (count > LICENSE_MAX) {
            throw new OrderCreationException(
                    "DIGITAL order licenseCount cannot exceed " + LICENSE_MAX + ", got: " + count);
        }
    }


}
