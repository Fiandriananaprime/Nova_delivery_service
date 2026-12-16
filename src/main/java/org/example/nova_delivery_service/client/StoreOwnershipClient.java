package org.example.nova_delivery_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

@Component
public class StoreOwnershipClient {
    private final HttpClient httpClient;
    private final String storeServiceUrl;
    private final String internalToken;

    public StoreOwnershipClient(
            @Value("${store.service.url:}") String storeServiceUrl,
            @Value("${internal.service.token:}") String internalToken
    ) {
        this.storeServiceUrl = storeServiceUrl == null ? "" : storeServiceUrl.replaceAll("/+$", "");
        this.internalToken = internalToken == null ? "" : internalToken;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public boolean isOwnedBy(UUID userId, UUID storeId) {
        if (storeServiceUrl.isBlank() || internalToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Store ownership verification is not configured.");
        }

        String encodedUserId = URLEncoder.encode(userId.toString(), StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(storeServiceUrl + "/internal/stores/" + storeId + "/ownership?userId=" + encodedUserId))
                .timeout(Duration.ofSeconds(10))
                .header("X-Internal-Service-Token", internalToken)
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Store ownership verification failed.");
            }
            String body = response.body().trim();
            if ("{\"owned\":true}".equals(body)) return true;
            if ("{\"owned\":false}".equals(body)) return false;
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Store ownership service returned an invalid response.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Store ownership verification was interrupted.", exception);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Store ownership service is unavailable.", exception);
        }
    }
}
