package com.klef.soa.sdp.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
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

import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.security.JwtUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "booking.vehicle-status-reconciliation-initial-delay=3600000",
        "booking.vehicle-status-reconciliation-delay=3600000"
})
@DisplayName("BookingService Feign Consumer Contract Tests (AssertJ)")
class BookingFeignContractTest {

    private static HttpServer mockServer;
    private static final AtomicReference<String> lastPath = new AtomicReference<>();
    private static final AtomicReference<String> lastQuery = new AtomicReference<>();
    private static final AtomicReference<String> lastAuthHeader = new AtomicReference<>();

    @Autowired
    private UserClient userClient;

    @Autowired
    private VehicleClient vehicleClient;

    @Autowired
    private JwtUtil jwtUtil;

    @DynamicPropertySource
    static void registerServiceUrls(DynamicPropertyRegistry registry) throws IOException {
        mockServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockServer.createContext("/", BookingFeignContractTest::handleRequest);
        mockServer.start();
        String baseUrl = "http://localhost:" + mockServer.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.user-service[0].uri", () -> baseUrl);
        registry.add("spring.cloud.discovery.client.simple.instances.vehicle-service[0].uri", () -> baseUrl);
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

        String path = exchange.getRequestURI().getPath();
        int status = 200;
        String body;

        if ("/user/display/42".equals(path)) {
            body = """
                    {"id":42,"name":"Contract User","email":"c@driveease.com","contact":"9876543210","role":"CUSTOMER"}
                    """;
        } else if ("/user/display/999".equals(path)) {
            status = 404;
            body = "{\"status\":404,\"message\":\"User not found\"}";
        } else if ("/vehicle/display/10".equals(path)) {
            body = """
                    {"id":10,"vehicleNumber":"AP39-CT-10","name":"Innova","brand":"Toyota","model":"2025","category":"SUV","pricePerDay":95.0,"pricePerKm":14.0,"status":"AVAILABLE","location":"Airport","fuelType":"Hybrid","seatingCapacity":7,"assignedDriverId":77}
                    """;
        } else if (path.startsWith("/vehicle/updatestatus/10") || path.startsWith("/vehicle/10/assign-trip")) {
            body = """
                    {"id":10,"status":"RENTED","assignedDriverId":77,"currentTripBookingId":501}
                    """;
        } else {
            status = 404;
            body = "{\"status\":404,\"message\":\"Not found\"}";
        }

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Test
    @DisplayName("UserClient relays Authorization header and deserializes UserResponse contract")
    void userClientContractAndHeaderRelay() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer incoming-customer-jwt");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        UserResponse user = userClient.getUserById(42L);

        assertThat(lastPath.get()).isEqualTo("/user/display/42");
        assertThat(lastAuthHeader.get()).isEqualTo("Bearer incoming-customer-jwt");
        assertThat(user.getId()).isEqualTo(42L);
        assertThat(user.getEmail()).isEqualTo("c@driveease.com");
        assertThat(user.getRole()).isEqualTo("CUSTOMER");
    }

    @Test
    @DisplayName("UserClient maps provider 404 to ResourceNotFoundException instead of 503")
    void userClientPreservesNotFound() {
        assertThatThrownBy(() -> userClient.getUserById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("VehicleClient deserializes VehicleResponse and injects SERVICE JWT for status/trip updates")
    void vehicleClientContractAndServiceToken() {
        VehicleResponse vehicle = vehicleClient.getVehicleById(10L);
        assertThat(vehicle.getId()).isEqualTo(10L);
        assertThat(vehicle.getPricePerKm()).isEqualTo(14.0);
        assertThat(vehicle.getSeatingCapacity()).isEqualTo(7);
        assertThat(vehicle.getAssignedDriverId()).isEqualTo(77L);

        VehicleResponse updated = vehicleClient.assignTrip(10L, 501L);
        assertThat(lastPath.get()).isEqualTo("/vehicle/10/assign-trip");
        assertThat(lastQuery.get()).isEqualTo("bookingId=501");
        assertThat(lastAuthHeader.get()).startsWith("Bearer ");
        String serviceToken = lastAuthHeader.get().substring(7);
        assertThat(jwtUtil.extractAuthorities(serviceToken))
                .extracting("authority")
                .containsExactly("ROLE_SERVICE");
        assertThat(updated.getCurrentTripBookingId()).isEqualTo(501L);
    }
}
