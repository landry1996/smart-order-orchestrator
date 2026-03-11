package com.company.order.infrastructure.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;


/**
 * ENTITÉ R2DBC — Représentation SQL d'un record DLQ.
 * Partie 2 : table d'audit pour tous les messages tombés en Dead Letter.
 * Strictement confinée dans infrastructure/persistence.
 */
@Table("dead_letter_queue")
public class DlqEntity {

    @Id
    @Column("order_id")
    private String orderId;

    @Column("correlation_id")
    private String correlationId;

    @Column("original_topic")
    private String originalTopic;

    @Column("original_offset")
    private Long originalOffset;

    @Column("exception_class")
    private String exceptionClass;

    @Column("exception_message")
    private String exceptionMessage;

    @Column("raw_payload")
    private String rawPayload;

    @Column("arrived_at")
    private Instant arrivedAt;

    @Column("status")
    private String status;

    public DlqEntity() {
    }

    public DlqEntity(String orderId, String correlationId, String originalTopic, Long originalOffset, String exceptionClass, String exceptionMessage, String rawPayload, Instant arrivedAt, String status) {
        this.orderId = orderId;
        this.correlationId = correlationId;
        this.originalTopic = originalTopic;
        this.originalOffset = originalOffset;
        this.exceptionClass = exceptionClass;
        this.exceptionMessage = exceptionMessage;
        this.rawPayload = rawPayload;
        this.arrivedAt = arrivedAt;
        this.status = status;
    }
 // ---- Builder --------
    public static Builder builder(){
        return new Builder();
    }

    public static class Builder{
        private String orderId;
        private String correlationId;
        private String originalTopic;
        private Long originalOffset;
        private String exceptionClass;
        private String exceptionMessage;
        private String rawPayload;
        private Instant arrivedAt;
        private String status;

        public Builder orderId(String orderId) {
            this.orderId = orderId;
            return this;
        }
        public Builder correlationId(String correlationId) {
            this.correlationId = correlationId;
            return this;
        }

        public Builder originalTopic(String originalTopic) {
            this.originalTopic = originalTopic;
            return this;
        }

        public Builder originalOffset(Long originalOffset) {
            this.originalOffset = originalOffset;
            return this;
        }

        public Builder exceptionClass(String exceptionClass) {
            this.exceptionClass = exceptionClass;
            return this;
        }

        public Builder exceptionMessage(String exceptionMessage) {
            this.exceptionMessage = exceptionMessage;
            return this;
        }

        public Builder rawPayload(String rawPayload) {
            this.rawPayload = rawPayload;
            return this;
        }

        public Builder arrivedAt(Instant arrivedAt) {
            this.arrivedAt = arrivedAt;
            return this;
        }

        public Builder status(String status) {
            this.status = status;
            return this;
        }

        public DlqEntity build(){
            return new DlqEntity(
                  orderId,
                  correlationId,
                  originalTopic,
                  originalOffset,
                  exceptionClass,
                  exceptionMessage,
                  rawPayload,
                  arrivedAt,
                  status
            );
        }
    }

    // --- Getter et Setter
    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getOriginalTopic() {
        return originalTopic;
    }

    public void setOriginalTopic(String originalTopic) {
        this.originalTopic = originalTopic;
    }

    public Long getOriginalOffset() {
        return originalOffset;
    }

    public void setOriginalOffset(Long originalOffset) {
        this.originalOffset = originalOffset;
    }

    public String getExceptionClass() {
        return exceptionClass;
    }

    public void setExceptionClass(String exceptionClass) {
        this.exceptionClass = exceptionClass;
    }

    public String getExceptionMessage() {
        return exceptionMessage;
    }

    public void setExceptionMessage(String exceptionMessage) {
        this.exceptionMessage = exceptionMessage;
    }

    public String getRawPayload() {
        return rawPayload;
    }

    public void setRawPayload(String rawPayload) {
        this.rawPayload = rawPayload;
    }

    public Instant getArrivedAt() {
        return arrivedAt;
    }

    public void setArrivedAt(Instant arrivedAt) {
        this.arrivedAt = arrivedAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    // toString
    @Override
    public String toString() {
        return "DlqEntity{" +
                "orderId='" + orderId + '\'' +
                ", correlationId='" + correlationId + '\'' +
                ", originalTopics='" + originalTopic + '\'' +
                ", originalOffset='" + originalOffset + '\'' +
                ", exceptionClass='" + exceptionClass + '\'' +
                ", arrivedAt='" + arrivedAt + '\'' +
                ", status='" + status + '\'' +
    '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DlqEntity other)) return false;
        return orderId != null && orderId.equals(other.orderId);
    }
    @Override
    public int hashCode() {
        return orderId != null ? orderId.hashCode() : 0;
    }
}
