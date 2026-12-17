package org.example.nova_delivery_service;

import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.domain.DeliveryStatusTransitions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryStatusTransitionsTest {
    @Test
    void allowsForwardProgressAndTemporaryPendingStates() {
        assertTrue(DeliveryStatusTransitions.allows(DeliveryStatus.pending, DeliveryStatus.preparing));
        assertTrue(DeliveryStatusTransitions.allows(DeliveryStatus.preparing, DeliveryStatus.processing));
        assertTrue(DeliveryStatusTransitions.allows(DeliveryStatus.processing, DeliveryStatus.pending));
        assertTrue(DeliveryStatusTransitions.allows(DeliveryStatus.processing, DeliveryStatus.delivered));
    }

    @Test
    void rejectsBackwardAndTerminalTransitions() {
        assertFalse(DeliveryStatusTransitions.allows(DeliveryStatus.processing, DeliveryStatus.preparing));
        assertFalse(DeliveryStatusTransitions.allows(DeliveryStatus.delivered, DeliveryStatus.pending));
        assertFalse(DeliveryStatusTransitions.allows(DeliveryStatus.cancelled, DeliveryStatus.processing));
        assertFalse(DeliveryStatusTransitions.allows(DeliveryStatus.failed, DeliveryStatus.delivered));
    }
}
