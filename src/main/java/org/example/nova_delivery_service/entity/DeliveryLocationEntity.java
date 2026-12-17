package org.example.nova_delivery_service.entity;

import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_location")
public class DeliveryLocationEntity {
    @Id
    private UUID id;
    @Column(name = "order_id", nullable = false, length = 120)
    private String orderId;
    @Column(nullable = false)
    private Double latitude;
    @Column(nullable = false)
    private Double longitude;
    private Double accuracy;
    private Double speed;
    private Double heading;
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected DeliveryLocationEntity() {
    }

    public DeliveryLocationEntity(String orderId, LocationInput location, Instant recordedAt) {
        id = UUID.randomUUID();
        this.orderId = orderId;
        latitude = location.latitude();
        longitude = location.longitude();
        accuracy = location.accuracy();
        speed = location.speed();
        heading = location.heading();
        this.recordedAt = recordedAt;
    }

    public UUID getId() { return id; }
    public String getOrderId() { return orderId; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Double getAccuracy() { return accuracy; }
    public Double getSpeed() { return speed; }
    public Double getHeading() { return heading; }
    public Instant getRecordedAt() { return recordedAt; }
}
