package org.example.nova_delivery_service.controller;

import org.example.nova_delivery_service.client.StoreOwnershipClient;
import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.Availability;
import org.example.nova_delivery_service.dto.DeliveryRequests.AvailabilityUpdate;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeliveryControllerTest {
    private final DeliveryService service = mock(DeliveryService.class);
    private final StoreOwnershipClient ownership = mock(StoreOwnershipClient.class);
    private final DeliveryController controller = new DeliveryController(service, ownership);

    @Test
    void enforcesAuthenticatedIdentityAndRolesOnAgentRoutes() {
        ResponseStatusException missingUser = assertThrows(ResponseStatusException.class,
                () -> controller.listOrders(null, "delivery", 1, 20, null));
        assertEquals(HttpStatus.UNAUTHORIZED, missingUser.getStatusCode());

        ResponseStatusException missingRole = assertThrows(ResponseStatusException.class,
                () -> controller.listOrders(UUID.randomUUID().toString(), null, 1, 20, null));
        assertEquals(HttpStatus.UNAUTHORIZED, missingRole.getStatusCode());

        ResponseStatusException badId = assertThrows(ResponseStatusException.class,
                () -> controller.listOrders("not-a-uuid", "delivery", 1, 20, null));
        assertEquals(HttpStatus.BAD_REQUEST, badId.getStatusCode());

        ResponseStatusException wrongRole = assertThrows(ResponseStatusException.class,
                () -> controller.listOrders(UUID.randomUUID().toString(), "buyer", 1, 20, null));
        assertEquals(HttpStatus.FORBIDDEN, wrongRole.getStatusCode());
        verify(service, never()).listAssignedOrders(any(), any(), any(Integer.class), any(Integer.class));
    }

    @Test
    void parsesAgentOrdersStatusAndRoleCaseInsensitively() {
        UUID agentId = UUID.randomUUID();
        controller.listOrders(agentId.toString(), "DELIVERY", 2, 10, DeliveryStatus.processing);
        verify(service).listAssignedOrders(agentId, DeliveryStatus.processing, 2, 10);

        controller.updateOrder("order-1", agentId.toString(), "delivery",
                new StatusUpdate(DeliveryStatus.preparing, null, null));
        verify(service).updateStatus("order-1", agentId, new StatusUpdate(DeliveryStatus.preparing, null, null));

        controller.updateAgentProfile(agentId.toString(), "delivery",
                new AvailabilityUpdate(Availability.offline));
        verify(service).updateAgentAvailability(agentId, Availability.offline);

        controller.getAgentProfile(agentId.toString(), "delivery");
        verify(service).getAgentProfile(agentId);

        controller.getAgentTracking("order-1", agentId.toString(), "delivery");
        verify(service).getAgentTracking("order-1", agentId);
    }

    @Test
    void validatesSellerStoreOwnershipBeforeListingOrTrackingDeliveries() {
        UUID sellerId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        ResponseStatusException missingStore = assertThrows(ResponseStatusException.class,
                () -> controller.listSellerDeliveries(sellerId.toString(), "seller", null, 1, 20, null));
        assertEquals(HttpStatus.BAD_REQUEST, missingStore.getStatusCode());

        ResponseStatusException badStore = assertThrows(ResponseStatusException.class,
                () -> controller.listSellerDeliveries(sellerId.toString(), "seller", "bad", 1, 20, null));
        assertEquals(HttpStatus.BAD_REQUEST, badStore.getStatusCode());

        when(ownership.isOwnedBy(sellerId, storeId)).thenReturn(false);
        ResponseStatusException foreignStore = assertThrows(ResponseStatusException.class,
                () -> controller.listSellerDeliveries(sellerId.toString(), "seller", storeId.toString(), 1, 20, null));
        assertEquals(HttpStatus.NOT_FOUND, foreignStore.getStatusCode());
        verify(service, never()).listSellerDeliveries(any(), any(), any(Integer.class), any(Integer.class));

        when(ownership.isOwnedBy(sellerId, storeId)).thenReturn(true);
        controller.listSellerDeliveries(sellerId.toString(), "seller", storeId.toString(), 1, 20, DeliveryStatus.delivered);
        verify(service).listSellerDeliveries(storeId, DeliveryStatus.delivered, 1, 20);

        controller.getSellerDelivery("order-1", sellerId.toString(), "seller", storeId.toString());
        verify(service).getSellerDeliveryTracking("order-1", storeId);
    }

    @Test
    void restrictsAdminRoutesAndValidatesAgentStatusFilter() {
        UUID adminId = UUID.randomUUID();

        ResponseStatusException seller = assertThrows(ResponseStatusException.class,
                () -> controller.listAgents(adminId.toString(), "seller", 1, 20, null));
        assertEquals(HttpStatus.FORBIDDEN, seller.getStatusCode());

        ResponseStatusException unknownStatus = assertThrows(ResponseStatusException.class,
                () -> controller.listAgents(adminId.toString(), "admin", 1, 20, "sleeping"));
        assertEquals(HttpStatus.BAD_REQUEST, unknownStatus.getStatusCode());

        controller.listAgents(adminId.toString(), "super_admin", 2, 5, "available");
        verify(service).listAgents(DeliveryAgentStatus.available, 2, 5);

        controller.assignOrder("order-1", adminId.toString(), "ADMIN", new Assignment(UUID.randomUUID()));
        verify(service).assignOrder(org.mockito.ArgumentMatchers.eq("order-1"),
                org.mockito.ArgumentMatchers.eq(adminId), any(Assignment.class));

        ResponseStatusException forbiddenAssign = assertThrows(ResponseStatusException.class,
                () -> controller.assignOrder("order-1", adminId.toString(), "delivery", new Assignment(UUID.randomUUID())));
        assertEquals(HttpStatus.FORBIDDEN, forbiddenAssign.getStatusCode());
    }

    @Test
    void scopesBuyerTrackingAndAllowsAdmins() {
        UUID buyerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        controller.getBuyerTracking("order-1", buyerId.toString(), "buyer");
        verify(service).getBuyerTracking("order-1", buyerId);

        controller.getBuyerTracking("order-1", adminId.toString(), "admin");
        verify(service).getAdminTracking("order-1");

        ResponseStatusException deliveryRole = assertThrows(ResponseStatusException.class,
                () -> controller.getBuyerTracking("order-1", buyerId.toString(), "delivery"));
        assertEquals(HttpStatus.FORBIDDEN, deliveryRole.getStatusCode());

        controller.getAdminTracking("order-2", adminId.toString(), "super_admin");
        verify(service).getAdminTracking("order-2");
    }
}
