package com.company.order.application;

import com.company.order.application.strategy.OrderProcessingStrategy;
import com.company.order.application.strategy.OrderStrategyFactory;
import com.company.order.domain.model.OrderType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("OrderStrategyFactory")
class OrderStrategyFactoryTest {

    @Test
    @DisplayName("should return correct strategy for each OrderType")
    void shouldReturnCorrectStrategy() {
        // ARRANGE — 3 stratégies mockées
        OrderProcessingStrategy physicalStrategy = mock(OrderProcessingStrategy.class);
        OrderProcessingStrategy digitalStrategy  = mock(OrderProcessingStrategy.class);
        OrderProcessingStrategy topUpStrategy    = mock(OrderProcessingStrategy.class);

        when(physicalStrategy.supportedType()).thenReturn(OrderType.PHYSICAL);
        when(digitalStrategy.supportedType()).thenReturn(OrderType.DIGITAL);
        when(topUpStrategy.supportedType()).thenReturn(OrderType.TOPUP);

        OrderStrategyFactory factory = new OrderStrategyFactory(
                List.of(physicalStrategy, digitalStrategy, topUpStrategy)
        );

        // ACT + ASSERT
        assertThat(factory.getStrategy(OrderType.PHYSICAL)).isSameAs(physicalStrategy);
        assertThat(factory.getStrategy(OrderType.DIGITAL)).isSameAs(digitalStrategy);
        assertThat(factory.getStrategy(OrderType.TOPUP)).isSameAs(topUpStrategy);
    }

    @Test
    @DisplayName("should throw at construction if a strategy is missing")
    void shouldFailFastWhenStrategyMissing() {
        // Seulement 2 stratégies sur 3
        OrderProcessingStrategy physicalStrategy = mock(OrderProcessingStrategy.class);
        OrderProcessingStrategy digitalStrategy  = mock(OrderProcessingStrategy.class);

        when(physicalStrategy.supportedType()).thenReturn(OrderType.PHYSICAL);
        when(digitalStrategy.supportedType()).thenReturn(OrderType.DIGITAL);

        // TOPUP manquant → IllegalStateException au démarrage
        assertThatThrownBy(() ->
                new OrderStrategyFactory(List.of(physicalStrategy, digitalStrategy))
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TOPUP");
    }
}
