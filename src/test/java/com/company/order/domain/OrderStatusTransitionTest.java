package com.company.order.domain;

import com.company.order.domain.model.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OrderStatus — transitions autorisées")
class OrderStatusTransitionTest {

    // ── PENDING ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PENDING → PROCESSING est autorisé")
    void pendingToProcessingAllowed() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.PROCESSING)).isTrue();
    }

    @Test
    @DisplayName("PENDING → COMPLETED est interdit")
    void pendingToCompletedForbidden() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.COMPLETED)).isFalse();
    }

    @Test
    @DisplayName("PENDING → FAILED est interdit")
    void pendingToFailedForbidden() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.FAILED)).isFalse();
    }

    @Test
    @DisplayName("PENDING → PENDING est interdit")
    void pendingToPendingForbidden() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.PENDING)).isFalse();
    }

    // ── PROCESSING ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("PROCESSING → COMPLETED est autorisé")
    void processingToCompletedAllowed() {
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.COMPLETED)).isTrue();
    }

    @Test
    @DisplayName("PROCESSING → FAILED est autorisé")
    void processingToFailedAllowed() {
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.FAILED)).isTrue();
    }

    @Test
    @DisplayName("PROCESSING → PENDING est interdit")
    void processingToPendingForbidden() {
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.PENDING)).isFalse();
    }

    @Test
    @DisplayName("PROCESSING → PROCESSING est interdit")
    void processingToProcessingForbidden() {
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.PROCESSING)).isFalse();
    }

    // ── COMPLETED — état terminal ─────────────────────────────────────────────

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    @DisplayName("COMPLETED ne peut transitionner vers aucun état")
    void completedIsTerminal(OrderStatus target) {
        assertThat(OrderStatus.COMPLETED.canTransitionTo(target)).isFalse();
    }

    // ── FAILED — état terminal ────────────────────────────────────────────────

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    @DisplayName("FAILED ne peut transitionner vers aucun état")
    void failedIsTerminal(OrderStatus target) {
        assertThat(OrderStatus.FAILED.canTransitionTo(target)).isFalse();
    }
}
