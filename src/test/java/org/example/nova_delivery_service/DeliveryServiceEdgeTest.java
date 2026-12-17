package org.example.nova_delivery_service;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.Availability;
import org.example.nova_delivery_service.dto.DeliveryRequests.EventInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.dto.DeliveryResponses.EventResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.OrderResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingResponse;
import org.example.nova_delivery_service.entity.DeliveryAgentEntity;
import org.example.nova_delivery_service.repository.DeliveryAgentRepository;
import org.example.nova_delivery_service.repository.DeliveryEventRepository;
import org.example.nova_delivery_service.repository.DeliveryLocationRepository;
import org.example.nova_delivery_service.repository.DeliveryOrderRepository;
import org.example.nova_delivery_service.service.DeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class DeliveryServiceEdgeTest {
    @Autowired
    private DeliveryService deliveryService;
    @Autowired
    private DeliveryAgentRepository agents;
    @Autowired
    private DeliveryOrderRepository orders;
    @Autowired
    private DeliveryEventRepository events;
    @Autowired
    private DeliveryLocationRepository locations;

    @BeforeEach
    void clearDeliveryData() {
        locations.deleteAll();
        events.deleteAll();
        orders.deleteAll();
        agents.deleteAll();
    }

    private UUID availableAgent() {
        UUID agentId = UUID.randomUUID();
        deliveryService.getAgentProfile(agentId);
        deliveryService.updateAgentAvailability(agentId, Availability.available);
        return agentId;
    }

    private String assignedOrder(UUID agentId) {
        String orderId = "ORD-" + UUID.randomUUID();
        deliveryService.assignOrder(orderId, UUID.randomUUID(), new Assignment(agentId));
        return orderId;
    }

    @Test
    void registrationIsIdempotentAndTrackingIsScopedToOwner() {
        UUID buyerId = UUID.randomUUID();
        UUID otherBuyer = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID otherStore = UUID.randomUUID();

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("", buyerId, storeId)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("x".repeat(121), buyerId, storeId)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("ORD-REG", null, storeId)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("ORD-REG", buyerId, null)).getStatusCode());

        deliveryService.registerOrder("ORD-REG", buyerId, storeId);
        deliveryService.registerOrder("ORD-REG", buyerId, storeId);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("ORD-REG", otherBuyer, storeId)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.registerOrder("ORD-REG", buyerId, otherStore)).getStatusCode());

        TrackingResponse buyerTracking = deliveryService.getBuyerTracking("ORD-REG", buyerId);
        assertEquals(DeliveryStatus.pending, buyerTracking.status());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> deliveryService.getBuyerTracking("ORD-REG", otherBuyer)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> deliveryService.getSellerDeliveryTracking("ORD-REG", otherStore)).getStatusCode());
        assertEquals(DeliveryStatus.pending, deliveryService.getSellerDeliveryTracking("ORD-REG", storeId).status());
        assertEquals(DeliveryStatus.pending, deliveryService.getAdminTracking("ORD-REG").status());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> deliveryService.getAdminTracking("missing-order")).getStatusCode());
    }

    @Test
    void validatesPendingReasonsOnStatusUpdates() {
        UUID agentId = availableAgent();
        String orderId = assignedOrder(agentId);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.updateStatus(orderId, agentId,
                        new StatusUpdate(DeliveryStatus.processing, DeliveryPendingReason.traffic, null))).getStatusCode());

        deliveryService.updateStatus(orderId, agentId,
                new StatusUpdate(DeliveryStatus.pending, DeliveryPendingReason.traffic, "Heavy traffic"));
        TrackingResponse pending = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(DeliveryStatus.pending, pending.status());
        assertEquals(DeliveryPendingReason.traffic, pending.pendingReason());

        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.processing, null, null));
        TrackingResponse processing = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(DeliveryStatus.processing, processing.status());
        assertNull(processing.pendingReason());
    }

    @Test
    void validatesEventPayloadsAndRecordsLocationEvents() {
        UUID agentId = availableAgent();
        UUID otherAgent = UUID.randomUUID();
        deliveryService.getAgentProfile(otherAgent);
        String orderId = assignedOrder(agentId);
        LocationInput validLocation = new LocationInput(
                null, -18.8792, 47.5079, 5.0, 0.0, 90.0, Instant.now());

        EventInput wrongOrder = new EventInput(null, "other-order", null, null,
                DeliveryEventType.location_updated, null, null, null, validLocation, null);
        EventInput agentAssigned = new EventInput(null, orderId, null, null,
                DeliveryEventType.assigned, null, null, null, null, null);
        EventInput missingStatus = new EventInput(null, orderId, null, null,
                DeliveryEventType.status_changed, null, null, null, null, null);
        EventInput mismatchedStatus = new EventInput(null, orderId, null, null,
                DeliveryEventType.traffic_delay, DeliveryStatus.processing, null, null, null, null);
        EventInput mismatchedReason = new EventInput(null, orderId, null, null,
                DeliveryEventType.traffic_delay, null, DeliveryPendingReason.vehicle_issue, null, null, null);
        EventInput missingLocation = new EventInput(null, orderId, null, null,
                DeliveryEventType.location_updated, null, null, null, null, null);
        LocationInput futureLocation = new LocationInput(
                null, -18.8792, 47.5079, null, null, null,
                Instant.now().plus(10, ChronoUnit.MINUTES));
        EventInput futureEvent = new EventInput(null, orderId, null, null,
                DeliveryEventType.location_updated, null, null, null, futureLocation, null);
        EventInput pendingReasonWithoutStatus = new EventInput(null, orderId, null, null,
                DeliveryEventType.status_changed, null, DeliveryPendingReason.traffic, null, null, null);

        for (EventInput invalid : new EventInput[]{
                wrongOrder, agentAssigned, missingStatus, mismatchedStatus, mismatchedReason,
                missingLocation, futureEvent, pendingReasonWithoutStatus
        }) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> deliveryService.recordEvent(orderId, agentId, invalid)).getStatusCode());
        }

        EventResponse delay = deliveryService.recordEvent(orderId, agentId, new EventInput(
                null, orderId, null, null, DeliveryEventType.traffic_delay,
                null, null, "Traffic delay", null, null));
        assertEquals(DeliveryStatus.pending, delay.status());
        assertEquals(DeliveryPendingReason.traffic, delay.pendingReason());

        EventResponse location = deliveryService.recordEvent(orderId, agentId, new EventInput(
                null, orderId, null, null, DeliveryEventType.location_updated,
                null, null, "Driver moved", validLocation, null));
        assertNotNull(location.location());
        assertEquals(47.5079, location.location().longitude());

        TrackingResponse tracking = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(1, tracking.history().size());
        assertNotNull(tracking.currentLocation());
        assertEquals(-18.8792, tracking.currentLocation().latitude());
        assertEquals(3, tracking.events().size());

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> deliveryService.recordEvent(orderId, otherAgent, new EventInput(
                        null, orderId, null, null, DeliveryEventType.location_updated,
                        null, null, null, validLocation, null))).getStatusCode());
    }

    @Test
    void enforcesAssignmentRulesAndAvailabilityTransitions() {
        UUID adminId = UUID.randomUUID();
        UUID agentA = UUID.randomUUID();
        UUID agentB = UUID.randomUUID();
        UUID agentC = UUID.randomUUID();
        deliveryService.getAgentProfile(agentA);
        deliveryService.getAgentProfile(agentB);
        deliveryService.getAgentProfile(agentC);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder(" ", adminId, new Assignment(agentA))).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder("x".repeat(121), adminId, new Assignment(agentA))).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder("ORD-1", adminId, new Assignment(UUID.randomUUID()))).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder("ORD-1", adminId, new Assignment(agentA))).getStatusCode());

        deliveryService.updateAgentAvailability(agentA, Availability.available);
        OrderResponse assigned = deliveryService.assignOrder("ORD-1", adminId, new Assignment(agentA));
        assertEquals(agentA, assigned.deliveryId());
        assertEquals(DeliveryAgentStatus.busy, deliveryService.getAgentProfile(agentA).status());

        OrderResponse repeated = deliveryService.assignOrder("ORD-1", adminId, new Assignment(agentA));
        assertEquals(agentA, repeated.deliveryId());

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.updateAgentAvailability(agentA, Availability.available)).getStatusCode());

        deliveryService.updateAgentAvailability(agentB, Availability.available);
        deliveryService.assignOrder("ORD-1", adminId, new Assignment(agentB));
        assertEquals(DeliveryAgentStatus.available, deliveryService.getAgentProfile(agentA).status());
        assertEquals(DeliveryAgentStatus.busy, deliveryService.getAgentProfile(agentB).status());

        deliveryService.updateStatus("ORD-1", agentB, new StatusUpdate(DeliveryStatus.preparing, null, null));
        deliveryService.updateStatus("ORD-1", agentB, new StatusUpdate(DeliveryStatus.processing, null, null));
        deliveryService.updateStatus("ORD-1", agentB, new StatusUpdate(DeliveryStatus.delivered, null, null));

        deliveryService.updateAgentAvailability(agentC, Availability.available);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder("ORD-1", adminId, new Assignment(agentC))).getStatusCode());

        DeliveryAgentEntity suspended = agents.findById(agentC).orElseThrow();
        suspended.setStatus(DeliveryAgentStatus.suspended);
        agents.save(suspended);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> deliveryService.updateAgentAvailability(agentC, Availability.offline)).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.listAgents(null, 0, 20)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> deliveryService.listAgents(null, 1, 101)).getStatusCode());
    }
}
