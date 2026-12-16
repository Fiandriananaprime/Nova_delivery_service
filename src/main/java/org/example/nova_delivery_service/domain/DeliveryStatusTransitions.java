package org.example.nova_delivery_service.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class DeliveryStatusTransitions {
    private static final Map<DeliveryStatus, Set<DeliveryStatus>> ALLOWED = Map.of(
            DeliveryStatus.pending, EnumSet.of(
                    DeliveryStatus.preparing, DeliveryStatus.processing,
                    DeliveryStatus.cancelled, DeliveryStatus.failed),
            DeliveryStatus.preparing, EnumSet.of(
                    DeliveryStatus.pending, DeliveryStatus.processing,
                    DeliveryStatus.cancelled, DeliveryStatus.failed),
            DeliveryStatus.processing, EnumSet.of(
                    DeliveryStatus.pending, DeliveryStatus.delivered,
                    DeliveryStatus.cancelled, DeliveryStatus.failed),
            DeliveryStatus.delivered, EnumSet.noneOf(DeliveryStatus.class),
            DeliveryStatus.cancelled, EnumSet.noneOf(DeliveryStatus.class),
            DeliveryStatus.failed, EnumSet.noneOf(DeliveryStatus.class)
    );

    private DeliveryStatusTransitions() {
    }

    public static boolean allows(DeliveryStatus current, DeliveryStatus next) {
        return current == next || ALLOWED.get(current).contains(next);
    }
}
