package org.example.nova_delivery_service;

import org.example.nova_delivery_service.client.OrderStatusCallbackClient;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.Availability;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingResponse;
import org.example.nova_delivery_service.entity.DeliveryCallbackOutboxEntity;
import org.example.nova_delivery_service.repository.DeliveryAgentRepository;
import org.example.nova_delivery_service.repository.DeliveryCallbackOutboxRepository;
import org.example.nova_delivery_service.repository.DeliveryEventRepository;
import org.example.nova_delivery_service.repository.DeliveryLocationRepository;
import org.example.nova_delivery_service.repository.DeliveryOrderRepository;
import org.example.nova_delivery_service.service.DeliveryCallbackOutboxService;
import org.example.nova_delivery_service.service.DeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "delivery.callback.retry-delay-ms=600000",
        "delivery.callback.retry-initial-delay-ms=600000"
})
class DeliveryCallbackConsistencyTest {
    @Autowired
    private DeliveryService deliveryService;
    @Autowired
    private DeliveryCallbackOutboxService callbackOutboxService;
    @Autowired
    private DeliveryCallbackOutboxRepository callbackOutboxRepository;
    @Autowired
    private DeliveryAgentRepository agents;
    @Autowired
    private DeliveryOrderRepository orders;
    @Autowired
    private DeliveryEventRepository events;
    @Autowired
    private DeliveryLocationRepository locations;
    @MockitoBean
    private OrderStatusCallbackClient callbackClient;

    @BeforeEach
    void clearDeliveryData() {
        callbackOutboxRepository.deleteAll();
        locations.deleteAll();
        events.deleteAll();
        orders.deleteAll();
        agents.deleteAll();
        doNothing().when(callbackClient).send(anyString(), anyString());
    }

    private String assignedOrderForAvailableAgent(UUID agentId) {
        deliveryService.getAgentProfile(agentId);
        deliveryService.updateAgentAvailability(agentId, Availability.available);
        String orderId = "ORD-CB-" + UUID.randomUUID();
        deliveryService.assignOrder(orderId, UUID.randomUUID(), new Assignment(agentId));
        return orderId;
    }

    @Test
    void callbackFailureDoesNotRollBackStatusAndRetriesFromTheOutboxOnce() {
        UUID agentId = UUID.randomUUID();
        String orderId = assignedOrderForAvailableAgent(agentId);
        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.preparing, null, null));
        long eventsBefore = deliveryService.getAgentTracking(orderId, agentId).events().size();
        doThrow(new IllegalStateException("order service unavailable"))
                .when(callbackClient).send(orderId, "out_of_delivery");

        deliveryService.updateStatus(orderId, agentId,
                new StatusUpdate(DeliveryStatus.processing, null, null));

        TrackingResponse tracking = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(DeliveryStatus.processing, tracking.status());
        assertEquals(eventsBefore + 1, tracking.events().size());
        List<DeliveryCallbackOutboxEntity> pending =
                callbackOutboxRepository.findTop50ByStatusOrderByCreatedAtAsc("pending");
        assertEquals(1, pending.size());

        callbackOutboxService.dispatchPending();
        DeliveryCallbackOutboxEntity failed =
                callbackOutboxRepository.findById(pending.get(0).getId()).orElseThrow();
        assertEquals("pending", failed.getStatus());
        assertEquals(1, failed.getAttempts());
        assertTrue(failed.getLastError().contains("unavailable"));
        assertEquals(DeliveryStatus.processing,
                deliveryService.getAgentTracking(orderId, agentId).status());

        doNothing().when(callbackClient).send(anyString(), anyString());
        callbackOutboxService.dispatchPending();
        callbackOutboxService.dispatchPending();

        DeliveryCallbackOutboxEntity delivered =
                callbackOutboxRepository.findById(pending.get(0).getId()).orElseThrow();
        assertEquals("delivered", delivered.getStatus());
        assertEquals(2, delivered.getAttempts());
        verify(callbackClient, times(2)).send(orderId, "out_of_delivery");
    }

    @Test
    void deliveredStatusIsKeptLocallyAndCallbackIsRetried() {
        UUID agentId = UUID.randomUUID();
        String orderId = assignedOrderForAvailableAgent(agentId);
        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.preparing, null, null));
        deliveryService.updateStatus(orderId, agentId, new StatusUpdate(DeliveryStatus.processing, null, null));
        callbackOutboxService.dispatchPending();
        doThrow(new IllegalStateException("order service unavailable"))
                .when(callbackClient).send(orderId, "delivered");

        deliveryService.updateStatus(orderId, agentId,
                new StatusUpdate(DeliveryStatus.delivered, null, null));

        TrackingResponse tracking = deliveryService.getAgentTracking(orderId, agentId);
        assertEquals(DeliveryStatus.delivered, tracking.status());
        assertTrue(tracking.events().stream().anyMatch(event -> event.status() == DeliveryStatus.delivered));
        callbackOutboxService.dispatchPending();
        verify(callbackClient).send(orderId, "delivered");

        doNothing().when(callbackClient).send(anyString(), anyString());
        callbackOutboxService.dispatchPending();
        assertTrue(callbackOutboxRepository.findTop50ByStatusOrderByCreatedAtAsc("pending").isEmpty());
        verify(callbackClient, times(2)).send(orderId, "delivered");
    }
}
