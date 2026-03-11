package com.company.order.application.validator;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.Money;
import com.company.order.domain.model.OrderType;
import org.springframework.stereotype.Component;

@Component
public class TopUpOrderValidator implements Ordervalidatable{

    private static final Money TOPUP_MAX = Money.of(1000.0, "EUR");
    private static final Money TOPUP_MIN = Money.of(5.0, "EUR");

    @Override
    public OrderType supports() {
        return OrderType.TOPUP;
    }

    @Override
    public void validate(CreateOrderCommand cmd) {

        if (cmd.accountId() == null || cmd.accountId().isBlank()){
            throw new OrderCreationException("TOPUP order required field 'accountId'");
        }

        if (cmd.amount().isZero()) {
            throw new OrderCreationException("TOPUP amount must be greater than zero");
        }

        if (cmd.amount().isGreaterThan(TOPUP_MAX)) {
            throw new OrderCreationException(
                    "TOPUP amount cannot exceed " + TOPUP_MAX + ", got: " + cmd.amount());
        }
        if (!cmd.amount().isGreaterThan(TOPUP_MIN) && !cmd.amount().equals(TOPUP_MIN)) {
            throw new OrderCreationException(
                    "TOPUP amount must be at least " + TOPUP_MIN + ", got: " + cmd.amount());
        }
    }


}
