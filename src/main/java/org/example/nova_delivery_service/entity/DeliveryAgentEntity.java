package org.example.nova_delivery_service.entity;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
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
@Table(name = "delivery_agent")
public class DeliveryAgentEntity {
    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 50)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryAgentStatus status;

    @Column(length = 200)
    private String vehicle;

    private Double lastLatitude;
    private Double lastLongitude;
    private Double lastAccuracy;
    private Double lastSpeed;
    private Double lastHeading;
    private Instant lastLocationAt;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected DeliveryAgentEntity() {
    }

    public DeliveryAgentEntity(UUID id, String name) {
        this.id = id;
        this.name = name;
        this.status = DeliveryAgentStatus.offline;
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

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public DeliveryAgentStatus getStatus() { return status; }
    public String getVehicle() { return vehicle; }
    public Double getLastLatitude() { return lastLatitude; }
    public Double getLastLongitude() { return lastLongitude; }
    public Double getLastAccuracy() { return lastAccuracy; }
    public Double getLastSpeed() { return lastSpeed; }
    public Double getLastHeading() { return lastHeading; }
    public Instant getLastLocationAt() { return lastLocationAt; }

    public void setStatus(DeliveryAgentStatus status) { this.status = status; }

    public void updateLocation(LocationInput location, Instant timestamp) {
        lastLatitude = location.latitude();
        lastLongitude = location.longitude();
        lastAccuracy = location.accuracy();
        lastSpeed = location.speed();
        lastHeading = location.heading();
        lastLocationAt = timestamp;
    }
}
