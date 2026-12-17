package org.example.nova_delivery_service.repository;

import jakarta.persistence.LockModeType;
import org.example.nova_delivery_service.entity.DeliveryCallbackOutboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliveryCallbackOutboxRepository extends JpaRepository<DeliveryCallbackOutboxEntity, UUID> {
    Optional<DeliveryCallbackOutboxEntity> findFirstByOrderIdAndTargetStatusAndStatusOrderByCreatedAtDesc(
            String orderId,
            String targetStatus,
            String status
    );

    List<DeliveryCallbackOutboxEntity> findTop50ByStatusOrderByCreatedAtAsc(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select outbox from DeliveryCallbackOutboxEntity outbox where outbox.id = :id")
    Optional<DeliveryCallbackOutboxEntity> findLockedById(@Param("id") UUID id);
}
