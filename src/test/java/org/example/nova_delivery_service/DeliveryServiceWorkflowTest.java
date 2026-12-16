package org.example.nova_delivery_service;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.Availability;
import org.example.nova_delivery_service.dto.DeliveryRequests.EventInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.dto.DeliveryResponses.OrderResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingResponse;
import org.example.nova_delivery_service.repository.DeliveryAgentRepository;
import org.example.nova_delivery_service.repository.DeliveryEventRepository;
import org.example.nova_delivery_service.repository.DeliveryLocationRepository;
import org.example.nova_delivery_service.repository.DeliveryOrderRepository;
import org.example.nova_delivery_service.service.DeliveryService;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class DeliveryServiceWorkflowTest {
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
    @Autowired
    private Validator validator;

    @BeforeEach
    void clearDeliveryData() {
        locations.deleteAll();
        events.deleteAll();
        orders.deleteAll();
        agents.deleteAll();
    }

    @Test
    void assignsOnlyAvailableAgentsAndRestrictsOrderAccessToOwner() {
        UUID agentId = UUID.randomUUID();
        UUID otherAgentId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        String orderId = "ORD-DELIVERY-001";
        deliveryService.getAgentProfile(agentId);
        deliveryService.getAgentProfile(otherAgentId);

        assertThrows(ResponseStatusException.class,
                () -> deliveryService.assignOrder(orderId, adminId, new Assignment(agentId)));
        deliveryService.updateAgentAvailability(agentId, Availability.available);
        OrderResponse assigned = deliveryService.assignOrder(orderId, adminId, new Assignment(agentId));

        assertEquals(orderId, assigned.id());
        assertEquals(agentId, assigned.deliveryId());
        assertEquals(DeliveryStatus.pending, assigned.deliveryTracking().status());
        assertThrows(ResponseStatusException.class,
                () -> deliveryService.getAssignedOrder(orderId, otherAgentId));
        assertEquals(DeliveryAgentStatus.busy, deliveryService.getAgentProfile(agentId).status());
    }

    @Test
    void tracksEventsAndLocationsAndRejectsInvalidStatusChangesAndCoordinates() {
        UUID agentId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        String orderId = "ORD-DELIVERY-002";
        deliveryService.getAgentProfile(agentId);
        deliveryService.updateAgentAvailability(agentId, Availability.available);
        deliveryService.assignOrder(orderId, adminId, new Assignment(agentId));

        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.preparing, null, null));
        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.processing, null, null));
        LocationInput location = new LocationInput(
                null,
                -18.8792,
                47.5079,
                5.0,
                0.0,
                90.0,
                Instant.now()
        );
        deliveryService.recordEvent(orderId, agentId, new EventInput(
                null,
                orderId,
                null,
                null,
                DeliveryEventType.location_updated,
                null,
                null,
                "Driver location updated",
                location,
                null
        ));

        TrackingResponse tracking = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(DeliveryStatus.processing, tracking.status());
        assertEquals(1, tracking.history().size());
        assertEquals(47.5079, tracking.currentLocation().longitude());
        assertFalse(tracking.events().isEmpty());
        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.delivered, null, null));
        assertThrows(ResponseStatusException.class,
                () -> deliveryService.updateStatus(
                        orderId,
                        agentId,
                        new StatusUpdate(DeliveryStatus.processing, null, null)
                ));
        assertFalse(validator.validate(new LocationInput(
                null, 90.01, 181.0, null, null, null, null
        )).isEmpty());
    }
}
