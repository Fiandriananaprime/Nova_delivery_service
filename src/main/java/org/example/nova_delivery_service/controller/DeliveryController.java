package org.example.nova_delivery_service.controller;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.client.StoreOwnershipClient;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.AvailabilityUpdate;
import org.example.nova_delivery_service.dto.DeliveryRequests.EventInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.dto.DeliveryResponses.AgentResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.EventResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.OrderResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.PageResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingResponse;
import org.example.nova_delivery_service.service.DeliveryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class DeliveryController {
    private final DeliveryService deliveryService;
    private final StoreOwnershipClient storeOwnershipClient;

    public DeliveryController(DeliveryService deliveryService, StoreOwnershipClient storeOwnershipClient) {
        this.deliveryService = deliveryService;
        this.storeOwnershipClient = storeOwnershipClient;
    }

    @GetMapping("/delivery/orders")
    public PageResponse<OrderResponse> listOrders(
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) DeliveryStatus status
    ) {
        UUID agentId = requireUser(userId, role, "delivery");
        return deliveryService.listAssignedOrders(agentId, status, page, limit);
    }

    @GetMapping("/delivery/orders/{id}")
    public OrderResponse getOrder(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role
    ) {
        return deliveryService.getAssignedOrder(id, requireUser(userId, role, "delivery"));
    }

    @PatchMapping("/delivery/orders/{id}")
    public OrderResponse updateOrder(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @Valid @RequestBody StatusUpdate update
    ) {
        return deliveryService.updateStatus(id, requireUser(userId, role, "delivery"), update);
    }

    @PostMapping("/delivery/orders/{id}/events")
    @ResponseStatus(HttpStatus.OK)
    public EventResponse recordEvent(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @Valid @RequestBody EventInput event
    ) {
        return deliveryService.recordEvent(id, requireUser(userId, role, "delivery"), event);
    }

    @GetMapping("/delivery/orders/{id}/tracking")
    public TrackingResponse getAgentTracking(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role
    ) {
        return deliveryService.getAgentTracking(id, requireUser(userId, role, "delivery"));
    }

    @GetMapping("/delivery/agents/me")
    public AgentResponse getAgentProfile(
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role
    ) {
        return deliveryService.getAgentProfile(requireUser(userId, role, "delivery"));
    }

    @PatchMapping("/delivery/agents/me")
    public AgentResponse updateAgentProfile(
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @Valid @RequestBody AvailabilityUpdate update
    ) {
        return deliveryService.updateAgentAvailability(
                requireUser(userId, role, "delivery"),
                update.status()
        );
    }

    @GetMapping("/seller/deliveries")
    public PageResponse<OrderResponse> listSellerDeliveries(
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @RequestHeader(name = "x-store-id", required = false) String storeId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) DeliveryStatus status
    ) {
        UUID sellerId = requireUser(userId, role, "seller");
        UUID ownedStoreId = requireOwnedStore(sellerId, storeId);
        return deliveryService.listSellerDeliveries(ownedStoreId, status, page, limit);
    }

    @GetMapping("/seller/deliveries/{id}")
    public TrackingResponse getSellerDelivery(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @RequestHeader(name = "x-store-id", required = false) String storeId
    ) {
        UUID sellerId = requireUser(userId, role, "seller");
        UUID ownedStoreId = requireOwnedStore(sellerId, storeId);
        return deliveryService.getSellerDeliveryTracking(id, ownedStoreId);
    }

    @GetMapping("/admin/delivery/agents")
    public PageResponse<AgentResponse> listAgents(
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String status
    ) {
        requireUser(userId, role, "admin", "super_admin");
        return deliveryService.listAgents(parseAgentStatus(status), page, limit);
    }

    @PostMapping("/admin/orders/{id}/assign-delivery")
    public OrderResponse assignOrder(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role,
            @Valid @RequestBody Assignment assignment
    ) {
        UUID adminId = requireUser(userId, role, "admin", "super_admin");
        return deliveryService.assignOrder(id, adminId, assignment);
    }

    @GetMapping("/orders/{id}/tracking")
    public TrackingResponse getBuyerTracking(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role
    ) {
        UUID requesterId = requireUser(userId, role, "buyer", "admin", "super_admin");
        if ("buyer".equalsIgnoreCase(role)) {
            return deliveryService.getBuyerTracking(id, requesterId);
        }
        return deliveryService.getAdminTracking(id);
    }

    @GetMapping("/admin/orders/{id}/tracking")
    public TrackingResponse getAdminTracking(
            @PathVariable String id,
            @RequestHeader(name = "x-user-id", required = false) String userId,
            @RequestHeader(name = "x-user-role", required = false) String role
    ) {
        requireUser(userId, role, "admin", "super_admin");
        return deliveryService.getAdminTracking(id);
    }

    private UUID requireUser(String rawUserId, String role, String... allowedRoles) {
        if (rawUserId == null || rawUserId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is required");
        }
        if (role == null || role.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated role is required");
        }
        boolean allowed = false;
        for (String allowedRole : allowedRoles) {
            if (allowedRole.equalsIgnoreCase(role)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role is not allowed");
        }
        try {
            return UUID.fromString(rawUserId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Authenticated user id must be a UUID");
        }
    }

    private UUID requireOwnedStore(UUID sellerId, String rawStoreId) {
        if (rawStoreId == null || rawStoreId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "X-Store-Id header is required");
        }
        final UUID storeId;
        try {
            storeId = UUID.fromString(rawStoreId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store id must be a UUID");
        }
        if (!storeOwnershipClient.isOwnedBy(sellerId, storeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found");
        }
        return storeId;
    }

    private DeliveryAgentStatus parseAgentStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return DeliveryAgentStatus.valueOf(status);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown delivery agent status");
        }
    }
}
