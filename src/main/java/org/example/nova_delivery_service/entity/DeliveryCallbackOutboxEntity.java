package org.example.nova_delivery_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_callback_outbox")
public class DeliveryCallbackOutboxEntity {
    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, length = 120)
    private String orderId;

    @Column(name = "target_status", nullable = false, length = 40)
    private String targetStatus;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 4000)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected DeliveryCallbackOutboxEntity() {
    }

    public DeliveryCallbackOutboxEntity(String orderId, String targetStatus) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.targetStatus = targetStatus;
        this.status = "pending";
        this.attempts = 0;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getTargetStatus() { return targetStatus; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeliveredAt() { return deliveredAt; }

    public void markDelivered() {
        this.attempts += 1;
        this.status = "delivered";
        this.deliveredAt = Instant.now();
        this.lastError = null;
    }

    public void markFailed(RuntimeException error) {
        this.attempts += 1;
        String message = error.getMessage() == null
                ? error.getClass().getSimpleName()
                : error.getMessage();
        this.lastError = message.length() > 1000 ? message.substring(0, 1000) : message;
    }
}
