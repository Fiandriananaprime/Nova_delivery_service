package org.example.nova_delivery_service.domain;

public enum DeliveryEventType {
    assigned,
    status_changed,
    vehicle_loaded,
    delivery_started,
    location_updated,
    traffic_delay,
    vehicle_issue,
    arrived,
    delivery_completed,
    delivery_failed,
    note
}
