package org.example.nova_delivery_service;

import com.sun.net.httpserver.HttpServer;
import org.example.nova_delivery_service.client.OrderStatusCallbackClient;
import org.example.nova_delivery_service.client.StoreOwnershipClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryClientsTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String startServer(int status, String responseBody, AtomicReference<String> capturedPath,
                               AtomicReference<String> capturedToken, AtomicReference<String> capturedBody,
                               AtomicInteger calls) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            if (capturedPath != null) capturedPath.set(exchange.getRequestURI().toString());
            if (capturedToken != null) capturedToken.set(exchange.getRequestHeaders().getFirst("x-internal-service-token"));
            if (capturedBody != null) {
                capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            }
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void orderStatusCallbackPostsSignedStatusPayloadAndFailsOnNon2xx() throws Exception {
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> token = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        AtomicInteger calls = new AtomicInteger();
        String url = startServer(200, "{}", path, token, body, calls);
        OrderStatusCallbackClient client = new OrderStatusCallbackClient(url + "/", "internal-token");

        assertTrue(client.isConfigured());
        client.send("order-1", "delivered");

        assertEquals(1, calls.get());
        assertEquals("/internal/delivery/status", path.get());
        assertEquals("internal-token", token.get());
        assertEquals("{\"orderId\":\"order-1\",\"status\":\"delivered\"}", body.get());

        server.stop(0);
        server = null;
        String failingUrl = startServer(500, "error", null, null, null, new AtomicInteger());
        OrderStatusCallbackClient failing = new OrderStatusCallbackClient(failingUrl, "internal-token");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> failing.send("order-1", "delivered"));
        assertTrue(error.getMessage().contains("HTTP 500"));
    }

    @Test
    void orderStatusCallbackIsNoOpWhenNotConfigured() {
        OrderStatusCallbackClient client = new OrderStatusCallbackClient("", "internal-token");
        assertFalse(client.isConfigured());
        client.send("order-1", "delivered");
    }

    @Test
    void storeOwnershipClientParsesOwnedResponsesAndVerifiesRequest() throws Exception {
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> token = new AtomicReference<>();
        String url = startServer(200, "{\"owned\":true}", path, token, null, new AtomicInteger());
        StoreOwnershipClient client = new StoreOwnershipClient(url + "/", "internal-token");
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        assertTrue(client.isOwnedBy(userId, storeId));
        assertEquals("/internal/stores/" + storeId + "/ownership?userId=" + userId, path.get());
        assertEquals("internal-token", token.get());

        server.stop(0);
        server = null;
        String falseUrl = startServer(200, "{\"owned\":false}", null, null, null, new AtomicInteger());
        StoreOwnershipClient falseClient = new StoreOwnershipClient(falseUrl, "internal-token");
        assertFalse(falseClient.isOwnedBy(userId, storeId));
    }

    @Test
    void storeOwnershipClientRejectsInvalidResponsesAndFailures() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        String invalidUrl = startServer(200, "not-json", null, null, null, new AtomicInteger());
        StoreOwnershipClient invalid = new StoreOwnershipClient(invalidUrl, "internal-token");
        ResponseStatusException invalidError = assertThrows(ResponseStatusException.class,
                () -> invalid.isOwnedBy(userId, storeId));
        assertEquals(HttpStatus.BAD_GATEWAY, invalidError.getStatusCode());

        server.stop(0);
        server = null;
        String failingUrl = startServer(500, "error", null, null, null, new AtomicInteger());
        StoreOwnershipClient failing = new StoreOwnershipClient(failingUrl, "internal-token");
        ResponseStatusException failingError = assertThrows(ResponseStatusException.class,
                () -> failing.isOwnedBy(userId, storeId));
        assertEquals(HttpStatus.BAD_GATEWAY, failingError.getStatusCode());

        StoreOwnershipClient unconfigured = new StoreOwnershipClient("", "internal-token");
        ResponseStatusException unavailable = assertThrows(ResponseStatusException.class,
                () -> unconfigured.isOwnedBy(userId, storeId));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatusCode());
    }
}
