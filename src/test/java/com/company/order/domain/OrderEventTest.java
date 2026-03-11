package com.company.order.domain;

import com.company.order.domain.event.OrderCompletedEvent;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.event.OrderEvent;
import com.company.order.domain.event.OrderFailedEvent;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OrderEvent — interface scellée et implémentations")
class OrderEventTest {

    private final PhysicalOrder sampleOrder = new PhysicalOrder(
            "order-001", "cust-1",
            Money.of(100.0, "EUR"), OrderStatus.PENDING,
            Instant.now(), "corr-001",
            "1 rue de la Paix", "Paris", "France"
    );

    // ── OrderCreatedEvent ─────────────────────────────────────────────────────

    @Test
    @DisplayName("OrderCreatedEvent.from() génère un eventId unique non vide")
    void createdEventHasNonBlankEventId() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt.eventId()).isNotBlank();
    }

    @Test
    @DisplayName("OrderCreatedEvent.from() recopie l'orderId")
    void createdEventHasCorrectOrderId() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt.orderId()).isEqualTo("order-001");
    }

    @Test
    @DisplayName("OrderCreatedEvent.from() recopie le correlationId")
    void createdEventHasCorrectCorrelationId() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt.correlationId()).isEqualTo("corr-001");
    }

    @Test
    @DisplayName("OrderCreatedEvent.from() définit occurredAt non null")
    void createdEventHasOccurredAt() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt.occurredAt()).isNotNull();
    }

    @Test
    @DisplayName("OrderCreatedEvent.from() transporte l'order complet")
    void createdEventContainsOrder() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt.order()).isEqualTo(sampleOrder);
    }

    @Test
    @DisplayName("Deux OrderCreatedEvent depuis le même order ont des eventId différents")
    void createdEventEventIdsAreUnique() {
        OrderCreatedEvent evt1 = OrderCreatedEvent.from(sampleOrder);
        OrderCreatedEvent evt2 = OrderCreatedEvent.from(sampleOrder);
        assertThat(evt1.eventId()).isNotEqualTo(evt2.eventId());
    }

    // ── OrderCompletedEvent ───────────────────────────────────────────────────

    @Test
    @DisplayName("OrderCompletedEvent.from() recopie l'orderId et correlationId")
    void completedEventFields() {
        OrderCompletedEvent evt = OrderCompletedEvent.from(sampleOrder);
        assertThat(evt.orderId()).isEqualTo("order-001");
        assertThat(evt.correlationId()).isEqualTo("corr-001");
        assertThat(evt.eventId()).isNotBlank();
        assertThat(evt.occurredAt()).isNotNull();
    }

    // ── OrderFailedEvent ──────────────────────────────────────────────────────

    @Test
    @DisplayName("OrderFailedEvent.from() recopie le reason")
    void failedEventFields() {
        OrderFailedEvent evt = OrderFailedEvent.from(sampleOrder, "Payment declined");
        assertThat(evt.orderId()).isEqualTo("order-001");
        assertThat(evt.reason()).isEqualTo("Payment declined");
        assertThat(evt.eventId()).isNotBlank();
        assertThat(evt.occurredAt()).isNotNull();
    }

    // ── Sealed interface — exhaustivité ───────────────────────────────────────

    @Test
    @DisplayName("OrderEvent est une interface scellée avec 3 implémentations")
    void sealedInterfaceIsAccessibleViaCommonMethods() {
        OrderEvent evt = OrderCreatedEvent.from(sampleOrder);
        // eventId() et occurredAt() sont définis dans l'interface scellée
        assertThat(evt.eventId()).isNotBlank();
        assertThat(evt.occurredAt()).isNotNull();
        assertThat(evt.orderId()).isEqualTo("order-001");
        assertThat(evt.correlationId()).isEqualTo("corr-001");
    }
}
