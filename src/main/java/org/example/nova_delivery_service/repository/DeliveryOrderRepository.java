package org.example.nova_delivery_service.repository;

import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.entity.DeliveryOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrderEntity, String> {
    Page<DeliveryOrderEntity> findByAssignedAgentId(UUID agentId, Pageable pageable);
    Page<DeliveryOrderEntity> findByAssignedAgentIdAndStatus(
            UUID agentId,
            DeliveryStatus status,
            Pageable pageable
    );
    Page<DeliveryOrderEntity> findByStoreId(UUID storeId, Pageable pageable);
    Page<DeliveryOrderEntity> findByStoreIdAndStatus(UUID storeId, DeliveryStatus status, Pageable pageable);
    long countByAssignedAgentIdAndStatusNotIn(UUID agentId, Collection<DeliveryStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select deliveryOrder from DeliveryOrderEntity deliveryOrder where deliveryOrder.orderId = :orderId")
    Optional<DeliveryOrderEntity> findLockedById(@Param("orderId") String orderId);
}
