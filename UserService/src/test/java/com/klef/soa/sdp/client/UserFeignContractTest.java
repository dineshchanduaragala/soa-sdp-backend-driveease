package com.klef.soa.sdp.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.klef.soa.sdp.dto.BookingDTO;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

@SpringBootTest(properties = "eureka.client.enabled=false")
@DisplayName("UserService Feign Consumer Contract Tests (AssertJ)")
class UserFeignContractTest {

    private static HttpServer mockServer;
    private static final AtomicReference<String> lastPath = new AtomicReference<>();
    private static final AtomicReference<String> lastQuery = new AtomicReference<>();
    private static final AtomicReference<String> lastAuthHeader = new AtomicReference<>();

    @Autowired
    private BookingClient bookingClient;

    @DynamicPropertySource
    static void registerServiceUrl(DynamicPropertyRegistry registry) throws IOException {
        mockServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockServer.createContext("/", UserFeignContractTest::handleRequest);
        mockServer.start();
        String baseUrl = "http://localhost:" + mockServer.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.booking-service[0].uri", () -> baseUrl);
    }

    @AfterAll
    static void stopServer() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void handleRequest(HttpExchange exchange) throws IOException {
        lastPath.set(exchange.getRequestURI().getPath());
        lastQuery.set(exchange.getRequestURI().getQuery());
        lastAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));

        String query = exchange.getRequestURI().getQuery();
        int status = 200;
        String body;

        if ("userid=42".equals(query)) {
            body = """
                    [{"id":501,"userId":42,"vehicleId":10,"assignedDriverId":77,"source":"Vijayawada","destination":"Guntur","noOfPassengers":3,"distanceKm":45.0,"startDate":"2026-12-01","endDate":"2026-12-03","status":"CONFIRMED","totalAmount":840.0}]
                    """;
        } else {
            status = 404;
            body = "{\"status\":404,\"message\":\"No bookings found\"}";
        }

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Test
    @DisplayName("BookingClient relays Authorization header and deserializes BookingDTO list contract")
    void bookingClientContractAndHeaderRelay() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer user-jwt-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        List<BookingDTO> bookings = bookingClient.getBookingsByUserId(42L);

        assertThat(lastPath.get()).isEqualTo("/booking/displaybyuser");
        assertThat(lastQuery.get()).isEqualTo("userid=42");
        assertThat(lastAuthHeader.get()).isEqualTo("Bearer user-jwt-token");
        assertThat(bookings).hasSize(1);
        assertThat(bookings.get(0).getSource()).isEqualTo("Vijayawada");
        assertThat(bookings.get(0).getDestination()).isEqualTo("Guntur");
        assertThat(bookings.get(0).getNoOfPassengers()).isEqualTo(3);
        assertThat(bookings.get(0).getAssignedDriverId()).isEqualTo(77L);
    }

    @Test
    @DisplayName("BookingClient maps provider 404 to ResourceNotFoundException")
    void bookingClientMapsNotFound() {
        assertThatThrownBy(() -> bookingClient.getBookingsByUserId(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
