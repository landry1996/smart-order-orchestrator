package com.company.order.domain;

import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OrderResult — factory methods")
class OrderResultTest {

    @Test
    @DisplayName("accepted() retourne le statut PENDING avec l'orderId")
    void acceptedHasPendingStatus() {
        OrderResult result = OrderResult.accepted("order-001");
        assertThat(result.orderId()).isEqualTo("order-001");
        assertThat(result.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(result.message()).isNotBlank();
    }

    @Test
    @DisplayName("completed() retourne le statut COMPLETED avec l'orderId")
    void completedHasCompletedStatus() {
        OrderResult result = OrderResult.completed("order-002");
        assertThat(result.orderId()).isEqualTo("order-002");
        assertThat(result.status()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(result.message()).isNotBlank();
    }

    @Test
    @DisplayName("failed() retourne le statut FAILED avec la raison")
    void failedHasFailedStatusAndReason() {
        OrderResult result = OrderResult.failed("order-003", "Payment declined");
        assertThat(result.orderId()).isEqualTo("order-003");
        assertThat(result.status()).isEqualTo(OrderStatus.FAILED);
        assertThat(result.message()).isEqualTo("Payment declined");
    }

    @Test
    @DisplayName("accepted() et completed() ont des messages différents")
    void acceptedAndCompletedHaveDifferentMessages() {
        OrderResult accepted  = OrderResult.accepted("x");
        OrderResult completed = OrderResult.completed("x");
        assertThat(accepted.message()).isNotEqualTo(completed.message());
    }
}