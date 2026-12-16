package org.example.nova_delivery_service.domain;

public enum DeliveryStatus {
    pending,
    preparing,
    processing,
    delivered,
    cancelled,
    failed
}
