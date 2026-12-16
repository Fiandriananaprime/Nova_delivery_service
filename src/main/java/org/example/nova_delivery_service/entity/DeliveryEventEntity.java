package org.example.nova_delivery_service.entity;

import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_event")
public class DeliveryEventEntity {
    @Id
    private UUID id;
    @Column(name = "order_id", nullable = false, length = 120)
    private String orderId;
    @Column(name = "delivery_id")
    private UUID deliveryId;
    @Column(name = "actor_id")
    private UUID actorId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private DeliveryEventType type;
    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private DeliveryStatus status;
    @Enumerated(EnumType.STRING)
    @Column(name = "pending_reason", length = 32)
    private DeliveryPendingReason pendingReason;
    @Column(length = 2000)
    private String message;
    private Double latitude;
    private Double longitude;
    private Double accuracy;
    private Double speed;
    private Double heading;
    @Column(name = "location_at")
    private Instant locationAt;
    @Column(nullable = false)
    private Instant createdAt;

    protected DeliveryEventEntity() {
    }

    public DeliveryEventEntity(
            String orderId,
            UUID deliveryId,
            UUID actorId,
            DeliveryEventType type,
            DeliveryStatus status,
            DeliveryPendingReason pendingReason,
            String message,
            LocationInput location,
            Instant locationAt,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.deliveryId = deliveryId;
        this.actorId = actorId;
        this.type = type;
        this.status = status;
        this.pendingReason = pendingReason;
        this.message = message;
        if (location != null) {
            latitude = location.latitude();
            longitude = location.longitude();
            accuracy = location.accuracy();
            speed = location.speed();
            heading = location.heading();
        }
        this.locationAt = locationAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getOrderId() { return orderId; }
    public UUID getDeliveryId() { return deliveryId; }
    public UUID getActorId() { return actorId; }
    public DeliveryEventType getType() { return type; }
    public DeliveryStatus getStatus() { return status; }
    public DeliveryPendingReason getPendingReason() { return pendingReason; }
    public String getMessage() { return message; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Double getAccuracy() { return accuracy; }
    public Double getSpeed() { return speed; }
    public Double getHeading() { return heading; }
    public Instant getLocationAt() { return locationAt; }
    public Instant getCreatedAt() { return createdAt; }
}
