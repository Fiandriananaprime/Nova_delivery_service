package org.example.nova_delivery_service.entity;

import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_order")
public class DeliveryOrderEntity {
    @Id
    @Column(name = "order_id", length = 120)
    private String orderId;

    @Column(name = "buyer_id")
    private UUID buyerId;

    @Column(name = "store_id")
    private UUID storeId;

    @Column(name = "assigned_agent_id")
    private UUID assignedAgentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "pending_reason", length = 32)
    private DeliveryPendingReason pendingReason;

    @Column(name = "estimated_delivery")
    private Instant estimatedDelivery;

    @Column(name = "current_latitude")
    private Double currentLatitude;
    @Column(name = "current_longitude")
    private Double currentLongitude;
    @Column(name = "current_accuracy")
    private Double currentAccuracy;
    @Column(name = "current_speed")
    private Double currentSpeed;
    @Column(name = "current_heading")
    private Double currentHeading;
    @Column(name = "current_location_at")
    private Instant currentLocationAt;

    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected DeliveryOrderEntity() {
    }

    public DeliveryOrderEntity(String orderId) {
        this.orderId = orderId;
        this.status = DeliveryStatus.pending;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getOrderId() { return orderId; }
    public UUID getBuyerId() { return buyerId; }
    public UUID getStoreId() { return storeId; }
    public UUID getAssignedAgentId() { return assignedAgentId; }
    public DeliveryStatus getStatus() { return status; }
    public DeliveryPendingReason getPendingReason() { return pendingReason; }
    public Instant getEstimatedDelivery() { return estimatedDelivery; }
    public Double getCurrentLatitude() { return currentLatitude; }
    public Double getCurrentLongitude() { return currentLongitude; }
    public Double getCurrentAccuracy() { return currentAccuracy; }
    public Double getCurrentSpeed() { return currentSpeed; }
    public Double getCurrentHeading() { return currentHeading; }
    public Instant getCurrentLocationAt() { return currentLocationAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void assignTo(UUID agentId) { assignedAgentId = agentId; }
    public void setBuyerIdForRegistration(UUID buyerId) { this.buyerId = buyerId; }
    public void setStoreIdForRegistration(UUID storeId) { this.storeId = storeId; }
    public void updateStatus(DeliveryStatus status, DeliveryPendingReason reason) {
        this.status = status;
        this.pendingReason = status == DeliveryStatus.pending ? reason : null;
    }

    public void updateLocation(LocationInput location, Instant timestamp) {
        currentLatitude = location.latitude();
        currentLongitude = location.longitude();
        currentAccuracy = location.accuracy();
        currentSpeed = location.speed();
        currentHeading = location.heading();
        currentLocationAt = timestamp;
    }
}
