package org.example.nova_delivery_service.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class GatewayServiceAuthFilterTest {
    private static final String TOKEN = "delivery-gateway-test-token-with-32-bytes!!";

    @Test
    void letsProbesPassWithoutAuthentication() throws Exception {
        GatewayServiceAuthFilter filter = new GatewayServiceAuthFilter(TOKEN);
        for (String path : new String[]{"/health", "/ready", "/actuator/health", "/actuator/health/liveness"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            verify(chain).doFilter(request, response);
            assertEquals(200, response.getStatus());
        }
    }

    @Test
    void failsClosedWhenTheConfiguredTokenIsTooShort() throws Exception {
        GatewayServiceAuthFilter filter = new GatewayServiceAuthFilter("short-token");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/delivery/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(503, response.getStatus());
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void rejectsMissingAndForgedTokens() throws Exception {
        GatewayServiceAuthFilter filter = new GatewayServiceAuthFilter(TOKEN);
        for (String supplied : new String[]{null, "forged-token", TOKEN + "x"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/delivery/orders");
            if (supplied != null) request.addHeader("x-internal-service-token", supplied);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(401, response.getStatus());
            verify(chain, never()).doFilter(request, response);
        }
    }

    @Test
    void acceptsTheConfiguredGatewayToken() throws Exception {
        GatewayServiceAuthFilter filter = new GatewayServiceAuthFilter(TOKEN);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/delivery/orders");
        request.addHeader("x-internal-service-token", TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        verify(chain).doFilter(request, response);
    }
}
