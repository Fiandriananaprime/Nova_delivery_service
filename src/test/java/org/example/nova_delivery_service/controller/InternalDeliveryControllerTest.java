package org.example.nova_delivery_service.controller;

import org.example.nova_delivery_service.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class InternalDeliveryControllerTest {
    private static final String TOKEN = "delivery-internal-test-token-with-32-bytes!!";

    @Test
    void failsClosedWhenInternalTokenIsNotConfigured() {
        DeliveryService service = mock(DeliveryService.class);
        InternalDeliveryController controller = new InternalDeliveryController(service, "");
        UUID buyerId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.register(TOKEN, "order-1", new InternalDeliveryController.Registration(buyerId, storeId)));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        verify(service, never()).registerOrder(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsMissingOrWrongTokenAndAcceptsTheConfiguredToken() {
        DeliveryService service = mock(DeliveryService.class);
        InternalDeliveryController controller = new InternalDeliveryController(service, TOKEN);
        UUID buyerId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        InternalDeliveryController.Registration registration = new InternalDeliveryController.Registration(buyerId, storeId);

        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> controller.register(null, "order-1", registration));
        assertEquals(HttpStatus.UNAUTHORIZED, missing.getStatusCode());

        ResponseStatusException wrong = assertThrows(ResponseStatusException.class,
                () -> controller.register("wrong-token", "order-1", registration));
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.getStatusCode());
        verify(service, never()).registerOrder(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        controller.register(TOKEN, "order-1", registration);
        verify(service).registerOrder("order-1", buyerId, storeId);
    }
}
