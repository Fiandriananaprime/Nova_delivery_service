package org.example.nova_delivery_service.controller;

import org.example.nova_delivery_service.service.DeliveryService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@RestController
public class InternalDeliveryController {
    private final DeliveryService deliveryService;
    private final String internalToken;

    public InternalDeliveryController(
            DeliveryService deliveryService,
            @Value("${internal.service.token:}") String internalToken
    ) {
        this.deliveryService = deliveryService;
        this.internalToken = internalToken == null ? "" : internalToken;
    }

    @PostMapping("/internal/orders/{orderId}/register")
    public void register(
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String suppliedToken,
            @PathVariable String orderId,
            @RequestBody Registration registration
    ) {
        requireToken(suppliedToken);
        deliveryService.registerOrder(orderId, registration.buyerId(), registration.storeId());
    }

    private void requireToken(String suppliedToken) {
        if (internalToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Internal service authentication is not configured.");
        }
        if (suppliedToken == null || !MessageDigest.isEqual(
                internalToken.getBytes(StandardCharsets.UTF_8),
                suppliedToken.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized internal request.");
        }
    }

    public record Registration(UUID buyerId, UUID storeId) {
    }
}
