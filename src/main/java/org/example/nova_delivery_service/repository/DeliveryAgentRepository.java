package org.example.nova_delivery_service.repository;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.entity.DeliveryAgentEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface DeliveryAgentRepository extends JpaRepository<DeliveryAgentEntity, UUID> {
    Page<DeliveryAgentEntity> findByStatus(DeliveryAgentStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select agent from DeliveryAgentEntity agent where agent.id = :agentId")
    Optional<DeliveryAgentEntity> findLockedById(@Param("agentId") UUID agentId);
}
