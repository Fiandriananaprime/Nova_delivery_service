package org.example.nova_delivery_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class OrderStatusCallbackClient {
    private final HttpClient httpClient;
    private final String orderServiceUrl;
    private final String internalToken;

    public OrderStatusCallbackClient(
            @Value("${order.service.url:}") String orderServiceUrl,
            @Value("${internal.service.token:}") String internalToken
    ) {
        this.orderServiceUrl = orderServiceUrl == null ? "" : orderServiceUrl.replaceAll("/+$", "");
        this.internalToken = internalToken == null ? "" : internalToken;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public boolean isConfigured() {
        return !orderServiceUrl.isBlank() && !internalToken.isBlank();
    }

    public void send(String orderId, String status) {
        if (!isConfigured()) {
            return;
        }
        try {
            byte[] body = ("{\"orderId\":\"" + orderId + "\",\"status\":\"" + status + "\"}")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(orderServiceUrl + "/internal/delivery/status"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Service-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Order status callback returned HTTP " + response.statusCode());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Order status callback was interrupted", exception);
        } catch (Exception exception) {
            if (exception instanceof IllegalStateException) {
                throw (IllegalStateException) exception;
            }
            throw new IllegalStateException("Order status callback failed", exception);
        }
    }

    public record Callback(String orderId, String status) {
    }
}
