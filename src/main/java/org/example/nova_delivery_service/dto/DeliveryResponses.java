package org.example.nova_delivery_service.dto;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DeliveryResponses {
    private DeliveryResponses() {
    }

    public record PageMeta(int page, int limit, long total, int totalPages) {
    }

    public record PageResponse<T>(List<T> data, PageMeta meta) {
    }

    public record TrackingPointResponse(
            UUID id,
            double latitude,
            double longitude,
            Instant timestamp,
            Double accuracy,
            Double speed,
            Double heading
    ) {
    }

    public record DriverResponse(UUID id, String name, String phone, String vehicle) {
    }

    public record EventResponse(
            UUID id,
            String orderId,
            UUID deliveryId,
            UUID actorId,
            DeliveryEventType type,
            DeliveryStatus status,
            DeliveryPendingReason pendingReason,
            String message,
            TrackingPointResponse location,
            Instant createdAt
    ) {
    }

    public record TrackingResponse(
            DeliveryStatus status,
            DeliveryPendingReason pendingReason,
            TrackingPointResponse currentLocation,
            Instant estimatedDelivery,
            DriverResponse driver,
            Instant updatedAt,
            List<TrackingPointResponse> history,
            List<EventResponse> events
    ) {
    }

    public record OrderResponse(String id, UUID deliveryId, TrackingResponse deliveryTracking) {
    }

    public record AgentResponse(
            UUID id,
            String name,
            String phone,
            DeliveryAgentStatus status,
            String vehicle,
            TrackingPointResponse lastLocation
    ) {
    }

    public record ErrorResponse(String error) {
    }
}
