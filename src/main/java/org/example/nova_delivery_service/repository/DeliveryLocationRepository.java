package org.example.nova_delivery_service.repository;

import org.example.nova_delivery_service.entity.DeliveryLocationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeliveryLocationRepository extends JpaRepository<DeliveryLocationEntity, UUID> {
    List<DeliveryLocationEntity> findByOrderIdOrderByRecordedAtAsc(String orderId);
    DeliveryLocationEntity findFirstByOrderIdOrderByRecordedAtDesc(String orderId);
}
