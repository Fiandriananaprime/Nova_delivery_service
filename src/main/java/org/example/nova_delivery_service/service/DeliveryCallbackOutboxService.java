package org.example.nova_delivery_service.service;

import org.example.nova_delivery_service.client.OrderStatusCallbackClient;
import org.example.nova_delivery_service.entity.DeliveryCallbackOutboxEntity;
import org.example.nova_delivery_service.repository.DeliveryCallbackOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DeliveryCallbackOutboxService {
    private static final Logger log = LoggerFactory.getLogger(DeliveryCallbackOutboxService.class);

    private final DeliveryCallbackOutboxRepository outboxRepository;
    private final OrderStatusCallbackClient callbackClient;

    public DeliveryCallbackOutboxService(
            DeliveryCallbackOutboxRepository outboxRepository,
            OrderStatusCallbackClient callbackClient
    ) {
        this.outboxRepository = outboxRepository;
        this.callbackClient = callbackClient;
    }

    @Transactional
    public void enqueue(String orderId, String targetStatus) {
        outboxRepository
                .findFirstByOrderIdAndTargetStatusAndStatusOrderByCreatedAtDesc(
                        orderId,
                        targetStatus,
                        "pending"
                )
                .orElseGet(() -> outboxRepository.save(
                        new DeliveryCallbackOutboxEntity(orderId, targetStatus)
                ));
    }

    @Scheduled(
            fixedDelayString = "${delivery.callback.retry-delay-ms:5000}",
            initialDelayString = "${delivery.callback.retry-initial-delay-ms:5000}"
    )
    @Transactional
    public void dispatchPending() {
        List<DeliveryCallbackOutboxEntity> pending =
                outboxRepository.findTop50ByStatusOrderByCreatedAtAsc("pending");
        for (DeliveryCallbackOutboxEntity entry : pending) {
            try {
                callbackClient.send(entry.getOrderId(), entry.getTargetStatus());
                entry.markDelivered();
            } catch (RuntimeException exception) {
                entry.markFailed(exception);
                log.warn(
                        "Delivery callback for order {} status {} failed; retry scheduled",
                        entry.getOrderId(),
                        entry.getTargetStatus(),
                        exception
                );
            }
            outboxRepository.save(entry);
        }
    }
}
