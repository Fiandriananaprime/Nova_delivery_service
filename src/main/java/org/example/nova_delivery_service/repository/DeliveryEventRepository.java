package org.example.nova_delivery_service.repository;

import org.example.nova_delivery_service.entity.DeliveryEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeliveryEventRepository extends JpaRepository<DeliveryEventEntity, UUID> {
    List<DeliveryEventEntity> findByOrderIdOrderByCreatedAtAsc(String orderId);
}
