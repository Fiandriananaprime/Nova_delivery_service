package org.example.nova_delivery_service.dto;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class DeliveryRequests {
    private DeliveryRequests() {
    }

    public record LocationInput(
            UUID id,
            @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
            @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
            @DecimalMin("0.0") Double accuracy,
            @DecimalMin("0.0") Double speed,
            @DecimalMin("0.0") @DecimalMax("360.0") Double heading,
            Instant timestamp
    ) {
    }

    public record StatusUpdate(
            @NotNull DeliveryStatus status,
            DeliveryPendingReason pendingReason,
            @Size(max = 2000) String message
    ) {
    }

    public record EventInput(
            UUID id,
            String orderId,
            UUID deliveryId,
            UUID actorId,
            @NotNull DeliveryEventType type,
            DeliveryStatus status,
            DeliveryPendingReason pendingReason,
            @Size(max = 2000) String message,
            @Valid LocationInput location,
            Instant createdAt
    ) {
    }

    public record AvailabilityUpdate(@NotNull Availability status) {
    }

    public enum Availability {
        available,
        busy,
        offline;

        public DeliveryAgentStatus toAgentStatus() {
            return DeliveryAgentStatus.valueOf(name());
        }
    }

    public record Assignment(@NotNull UUID deliveryId) {
    }
}
