package com.company.order.infrastructure.kafka;

import com.company.order.domain.event.OrderCompletedEvent;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.event.OrderFailedEvent;
import com.company.order.domain.model.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("KafkaEventPublisher — tests unitaires")
class KafkaEventPublisherTest {

    @Mock
    @SuppressWarnings("unchecked")
    private KafkaTemplate<String, Object> kafkaTemplate;

    private KafkaEventPublisher publisher;

    private final PhysicalOrder sampleOrder = new PhysicalOrder(
            "order-001", "cust-1",
            Money.of(100.0, "EUR"), OrderStatus.PENDING,
            Instant.now(), "corr-001",
            "Addr", "City", "Country"
    );

    @BeforeEach
    void setUp() {
        publisher = new KafkaEventPublisher(kafkaTemplate);
        // Inject @Value fields via ReflectionTestUtils
        ReflectionTestUtils.setField(publisher, "ORDER_CREATED",   "order.created");
        ReflectionTestUtils.setField(publisher, "ORDER_COMPLETED", "order.completed");
        ReflectionTestUtils.setField(publisher, "ORDER_FAILED",    "order.failed");
        ReflectionTestUtils.setField(publisher, "ORDER_DLT",       "order.created.DLT");
    }

    private SendResult<String, Object> mockSendResult(String topic) {
        RecordMetadata meta = new RecordMetadata(
                new TopicPartition(topic, 0), 0L, 0, 0L, 0, 0);
        ProducerRecord<String, Object> record = new ProducerRecord<>(topic, "key", new Object());
        return new SendResult<>(record, meta);
    }

    // ── OrderCreatedEvent ─────────────────────────────────────────────────────

    @Test
    @DisplayName("publish(OrderCreatedEvent) envoie sur le topic order.created")
    void publishCreatedEventUsesCorrectTopic() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);

        when(kafkaTemplate.send(eq("order.created"), eq("order-001"), eq(evt)))
                .thenReturn(CompletableFuture.completedFuture(mockSendResult("order.created")));

        StepVerifier.create(publisher.publish(evt))
                .verifyComplete();

        verify(kafkaTemplate).send("order.created", "order-001", evt);
    }

    // ── OrderCompletedEvent ───────────────────────────────────────────────────

    @Test
    @DisplayName("publish(OrderCompletedEvent) envoie sur le topic order.completed")
    void publishCompletedEventUsesCorrectTopic() {
        OrderCompletedEvent evt = OrderCompletedEvent.from(sampleOrder);

        when(kafkaTemplate.send(eq("order.completed"), eq("order-001"), eq(evt)))
                .thenReturn(CompletableFuture.completedFuture(mockSendResult("order.completed")));

        StepVerifier.create(publisher.publish(evt))
                .verifyComplete();

        verify(kafkaTemplate).send("order.completed", "order-001", evt);
    }

    // ── OrderFailedEvent ──────────────────────────────────────────────────────

    @Test
    @DisplayName("publish(OrderFailedEvent) envoie sur le topic order.failed")
    void publishFailedEventUsesCorrectTopic() {
        OrderFailedEvent evt = OrderFailedEvent.from(sampleOrder, "Payment declined");

        when(kafkaTemplate.send(eq("order.failed"), eq("order-001"), eq(evt)))
                .thenReturn(CompletableFuture.completedFuture(mockSendResult("order.failed")));

        StepVerifier.create(publisher.publish(evt))
                .verifyComplete();

        verify(kafkaTemplate).send("order.failed", "order-001", evt);
    }

    // ── Clé de partition ──────────────────────────────────────────────────────

    @Test
    @DisplayName("La clé Kafka est l'orderId pour garantir l'ordre par commande")
    void partitionKeyIsOrderId() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);

        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(mockSendResult("order.created")));

        publisher.publish(evt).block();

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("order.created"), keyCaptor.capture(), eq(evt));
        assertThat(keyCaptor.getValue()).isEqualTo("order-001");
    }

    // ── Erreur Kafka ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Erreur kafkaTemplate.send() se propage dans le Mono")
    void kafkaErrorPropagates() {
        OrderCreatedEvent evt = OrderCreatedEvent.from(sampleOrder);
        RuntimeException kafkaError = new RuntimeException("Kafka broker unavailable");

        CompletableFuture<SendResult<String, Object>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(kafkaError);

        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(failedFuture);

        StepVerifier.create(publisher.publish(evt))
                .expectError(RuntimeException.class)
                .verify();
    }
}
