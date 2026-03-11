package com.company.order.infrastructure.persistence;

import com.company.order.domain.model.OrderStatus;
import com.company.order.domain.model.OrderType;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * ENTITÉ R2DBC — Représentation SQL d'une commande.
 * Jamais exposée au domaine ni à l'application.
 * Colonnes nullable pour les champs spécifiques à chaque type :
 *   PHYSICAL  → shipping_address, shipping_city, shipping_country
 *   DIGITAL   → product_key, license_count
 *   TOPUP     → account_id
 */
@Table("orders")
public class OrderEntity {

    @Id
    @Column("order_id")
    private String orderId;

    @Column("customer_id")
    private String customerId;

    @Column("amount")
    private BigDecimal amount;

    @Column("currency")
    private String currency;

    @Column("status")
    private OrderStatus status;

    @Column("type")
    private OrderType type;

    @Column("created_at")
    private Instant createdAt;

    @Column("correlation_id")
    private String correlationId;

    // PHYSICAL
    @Column("shipping_address")
    private String shippingAddress;

    @Column("shipping_city")
    private String shippingCity;

    @Column("shipping_country")
    private String shippingCountry;

    // DIGITAL
    @Column("product_key")
    private String productKey;

    @Column("license_count")
    private Integer licenseCount;

    // TOPUP
    @Column("account_id")
    private String accountId;

    // AllArgsConstructor and NoArgsConstructor


    public OrderEntity() {
    }

    public OrderEntity(String orderId, String customerId, BigDecimal amount, String currency, OrderStatus status, OrderType type, Instant createdAt, String correlationId, String shippingAddress, String shippingCity, String shippingCountry, String productKey, Integer licenseCount, String accountId) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.type = type;
        this.createdAt = createdAt;
        this.correlationId = correlationId;
        this.shippingAddress = shippingAddress;
        this.shippingCity = shippingCity;
        this.shippingCountry = shippingCountry;
        this.productKey = productKey;
        this.licenseCount = licenseCount;
        this.accountId = accountId;
    }

    // Getter and Setter


    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public OrderType getType() {
        return type;
    }

    public void setType(OrderType type) {
        this.type = type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public String getShippingCity() {
        return shippingCity;
    }

    public void setShippingCity(String shippingCity) {
        this.shippingCity = shippingCity;
    }

    public String getShippingCountry() {
        return shippingCountry;
    }

    public void setShippingCountry(String shippingCountry) {
        this.shippingCountry = shippingCountry;
    }

    public String getProductKey() {
        return productKey;
    }

    public void setProductKey(String productKey) {
        this.productKey = productKey;
    }

    public Integer getLicenseCount() {
        return licenseCount;
    }

    public void setLicenseCount(Integer licenseCount) {
        this.licenseCount = licenseCount;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    // Builder

    public static Builder builder() {
        return new Builder();
    }
    public static class Builder {
        private String orderId;
        private String customerId;
        private BigDecimal amount;
        private String currency;
        private OrderStatus status;
        private OrderType type;
        private Instant createdAt;
        private String correlationId;
        private String shippingAddress;
        private String shippingCity;
        private String shippingCountry;
        private String productKey;
        private Integer licenseCount;
        private String accountId;

        public Builder orderId(String orderId) {
            this.orderId = orderId;
            return this;
        }

        public Builder customerId(String customerId) {
            this.customerId = customerId;
            return this;
        }

        public Builder amount(BigDecimal amount) {
            this.amount = amount;
            return this;
        }

        public Builder currency(String currency) {
            this.currency = currency;
            return this;
        }

        public Builder status(OrderStatus status) {
            this.status = status;
            return this;
        }

        public Builder type(OrderType type) {
            this.type = type;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder correlationId(String correlationId) {
            this.correlationId = correlationId;
            return this;
        }

        public Builder shippingAddress(String shippingAddress) {
            this.shippingAddress = shippingAddress;
            return this;
        }

        public Builder shippingCity(String shippingCity) {
            this.shippingCity = shippingCity;
            return this;
        }

        public Builder shippingCountry(String shippingCountry) {
            this.shippingCountry = shippingCountry;
            return this;
        }

        public Builder productKey(String productKey) {
            this.productKey = productKey;
            return this;
        }

        public Builder licenseCount(Integer licenseCount) {
            this.licenseCount = licenseCount;
            return this;
        }

        public Builder accountId(String accountId) {
            this.accountId = accountId;
            return this;
        }

        public OrderEntity build() {
            return new OrderEntity(
                    orderId,
                    customerId,
                    amount,
                    currency,
                    status,
                    type,
                    createdAt,
                    correlationId,
                    shippingAddress,
                    shippingCity,
                    shippingCountry,
                    productKey,
                    licenseCount,
                    accountId
            );
        }

    }

    @Override
    public String toString() {
        return "OrderEntity{" +
                "orderId='"   + orderId + '\'' +
                ", customerId='"   + customerId + '\'' +
                ", type='"   + type +
                ", status='"   + status +
                ", amount='"   + amount +
                ", currency='"   + currency + '\'' +
                ", createdAt='"   + createdAt + '\'' +
                ", correlationId='"   + correlationId + '\'' +
                '}';
    }

    // equals & hashCode

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OrderEntity other)) return false;
        return orderId != null && orderId.equals(other.orderId);
    }

    @Override
    public int hashCode() {
        return orderId != null ? orderId.hashCode() : 0;
    }
}
