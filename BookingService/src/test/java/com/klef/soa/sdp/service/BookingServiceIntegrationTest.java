package com.klef.soa.sdp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.client.UserClient;
import com.klef.soa.sdp.client.VehicleClient;
import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.exception.BookingException;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.BookingRepository;

@SpringBootTest(properties = {
        "booking.vehicle-status-reconciliation-initial-delay=3600000",
        "booking.vehicle-status-reconciliation-delay=3600000"
})
class BookingServiceIntegrationTest {

    private static final Long CUSTOMER_ID = 42L;
    private static final Long OTHER_CUSTOMER_ID = 84L;
    private final Set<Long> testVehicleIds = ConcurrentHashMap.newKeySet();

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    private final StubUserClient userClient = new StubUserClient();

    private final StubVehicleClient vehicleClient = new StubVehicleClient();

    @org.junit.jupiter.api.BeforeEach
    void setUpServiceClients() throws Exception {
        BookingServiceImpl target = AopTestUtils.getTargetObject(bookingService);
        ReflectionTestUtils.setField(target, "userClient", userClient);
        ReflectionTestUtils.setField(target, "vehicleClient", vehicleClient);
    }

    @AfterEach
    void cleanUpTestBookings() {
        testVehicleIds.stream()
                .flatMap(vehicleId -> bookingRepository.findByVehicleId(vehicleId).stream())
                .forEach(bookingRepository::delete);
        bookingRepository.flush();
        testVehicleIds.clear();
    }

    @Test
    void customerCannotReadOrUpdateAnotherCustomersBooking() {
        Long vehicleId = newTestVehicleId();
        Booking booking = saveBooking(CUSTOMER_ID, vehicleId, LocalDate.now().plusDays(30), 2);

        assertThrows(AccessDeniedException.class,
                () -> bookingService.getBookingById(booking.getId(), OTHER_CUSTOMER_ID, false));

        BookingRequest update = request(OTHER_CUSTOMER_ID, vehicleId,
                LocalDate.now().plusDays(31), LocalDate.now().plusDays(34));
        assertThrows(AccessDeniedException.class,
                () -> bookingService.updateBooking(booking.getId(), update, OTHER_CUSTOMER_ID, false));
        assertThrows(AccessDeniedException.class,
                () -> bookingService.cancelBooking(booking.getId(), OTHER_CUSTOMER_ID, false));
        assertThrows(AccessDeniedException.class,
                () -> bookingService.returnVehicle(booking.getId(), OTHER_CUSTOMER_ID, false));
        assertEquals(1, bookingService.getAllBookingsByUserId(
                OTHER_CUSTOMER_ID, CUSTOMER_ID, false).size());
    }

    @Test
    void customerBookingIgnoresBodyUserIdAndUpdateUsesActualServiceMethod() {
        Long vehicleId = newTestVehicleId();
        LocalDate start = LocalDate.now().plusDays(40);
        BookingRequest create = request(OTHER_CUSTOMER_ID, vehicleId, start, start.plusDays(2));

        var saved = bookingService.saveBooking(create, CUSTOMER_ID, false);
        assertEquals(CUSTOMER_ID, saved.getUserId());

        BookingRequest update = request(OTHER_CUSTOMER_ID, vehicleId, start, start.plusDays(4));
        var updated = bookingService.updateBooking(saved.getId(), update, CUSTOMER_ID, false);

        assertEquals(CUSTOMER_ID, updated.getUserId());
        assertEquals(start.plusDays(4), updated.getEndDate());
        assertEquals(300.0, updated.getTotalAmount());
    }

    @Test
    void failedVehicleStatusUpdateRollsBackBookingInsteadOfReturningSuccess() {
        Long vehicleId = newTestVehicleId();
        long countBefore = bookingRepository.count();
        vehicleClient.failNextStatusUpdate();

        assertThrows(DownstreamServiceException.class,
                () -> bookingService.saveBooking(
                        request(null, vehicleId, LocalDate.now().plusDays(50), LocalDate.now().plusDays(52)),
                        CUSTOMER_ID,
                        false));

        assertEquals(countBefore, bookingRepository.count());
    }

    @Test
    void overlappingBookingUpdateIsRejectedAndExistingDatesRemainUnchanged() {
        Long vehicleId = newTestVehicleId();
        LocalDate start = LocalDate.now().plusDays(60);
        saveBooking(CUSTOMER_ID, vehicleId, start, 3);
        Booking second = saveBooking(CUSTOMER_ID, vehicleId, start.plusDays(3), 3);

        BookingRequest conflictingUpdate = request(
                CUSTOMER_ID, vehicleId, start.plusDays(2), start.plusDays(5));

        assertThrows(BookingException.class,
                () -> bookingService.updateBooking(second.getId(), conflictingUpdate, CUSTOMER_ID, false));
        assertEquals(start.plusDays(3),
                bookingRepository.findById(second.getId()).orElseThrow().getStartDate());
    }

    @Test
    void cancellingOneBookingDoesNotMarkVehicleAvailableWhileAnotherActiveBookingExists() {
        Long vehicleId = newTestVehicleId();
        LocalDate start = LocalDate.now().plusDays(70);
        Booking first = saveBooking(CUSTOMER_ID, vehicleId, start, 2);
        Booking second = saveBooking(CUSTOMER_ID, vehicleId, start.plusDays(2), 2);

        bookingService.cancelBooking(first.getId(), CUSTOMER_ID, false);
        assertEquals("BOOKED", vehicleClient.status(vehicleId));

        bookingService.cancelBooking(second.getId(), CUSTOMER_ID, false);
        assertEquals("AVAILABLE", vehicleClient.status(vehicleId));
    }

    @Test
    void simultaneousRequestsForSameVehicleAndDatesCreateOnlyOneBooking() throws Exception {
        Long vehicleId = newTestVehicleId();
        LocalDate start = LocalDate.now().plusDays(90);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch startTogether = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> first = executor.submit(() ->
                    attemptConcurrentBooking(vehicleId, start, ready, startTogether));
            Future<Boolean> second = executor.submit(() ->
                    attemptConcurrentBooking(vehicleId, start, ready, startTogether));

            ready.await();
            startTogether.countDown();
            boolean firstSucceeded = first.get();
            boolean secondSucceeded = second.get();

            assertTrue(firstSucceeded ^ secondSucceeded);
            assertEquals(1, bookingRepository.findByVehicleId(vehicleId).size());
        } finally {
            startTogether.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    @Transactional
    void administratorCanReconcileBookingStateWithoutOverwritingMaintenance() {
        Long vehicleId = newTestVehicleId();
        saveBooking(CUSTOMER_ID, vehicleId, LocalDate.now().plusDays(110), 2);
        vehicleClient.setStatusForTest(vehicleId, "MAINTENANCE");

        bookingService.reconcileVehicleStatuses();

        assertEquals("MAINTENANCE", vehicleClient.status(vehicleId));
    }

    @Test
    void confirmedBookingCannotBeDeletedAndMaintenanceVehicleIsUnavailable() {
        Long vehicleId = newTestVehicleId();
        Booking confirmed = saveBooking(CUSTOMER_ID, vehicleId, LocalDate.now().plusDays(120), 2);

        assertThrows(BookingException.class, () -> bookingService.deleteBooking(confirmed.getId()));

        vehicleClient.setStatusForTest(vehicleId, "MAINTENANCE");
        assertEquals(false, bookingService.checkAvailability(
                vehicleId, LocalDate.now().plusDays(130), LocalDate.now().plusDays(132)));

        vehicleClient.throwNotFoundFor(vehicleId);
        assertThrows(ResourceNotFoundException.class, () -> bookingService.checkAvailability(
                vehicleId, LocalDate.now().plusDays(130), LocalDate.now().plusDays(132)));
    }

    @Test
    void bookingCalculatesTripCostValidatesPassengersAndSyncsTripAssignment() {
        Long vehicleId = newTestVehicleId();
        vehicleClient.setAssignedDriverForTest(vehicleId, 777L);

        BookingRequest overCapacity = new BookingRequest(
                null, vehicleId, "Vijayawada", "Hyderabad", 8, 280.0,
                LocalDate.now().plusDays(140), LocalDate.now().plusDays(142));
        assertThrows(BookingException.class,
                () -> bookingService.saveBooking(overCapacity, CUSTOMER_ID, false));

        BookingRequest validTrip = new BookingRequest(
                null, vehicleId, "Vijayawada", "Guntur", 4, 50.0,
                LocalDate.now().plusDays(140), LocalDate.now().plusDays(142));
        var created = bookingService.saveBooking(validTrip, CUSTOMER_ID, false);
        assertEquals("Vijayawada", created.getSource());
        assertEquals("Guntur", created.getDestination());
        assertEquals(4, created.getNoOfPassengers());
        assertEquals(777L, created.getAssignedDriverId());
        assertEquals(950.0, created.getTotalAmount());

        var started = bookingService.startTrip(created.getId());
        assertEquals("ACTIVE", started.getStatus());
        assertEquals(created.getId(), vehicleClient.assignedTrip(vehicleId));
        assertEquals("RENTED", vehicleClient.status(vehicleId));

        var returned = bookingService.returnVehicle(created.getId(), CUSTOMER_ID, false);
        assertEquals("COMPLETED", returned.getStatus());
        assertEquals(null, vehicleClient.assignedTrip(vehicleId));
        assertEquals("AVAILABLE", vehicleClient.status(vehicleId));
    }

    private boolean attemptConcurrentBooking(
            Long vehicleId,
            LocalDate start,
            CountDownLatch ready,
            CountDownLatch startTogether) throws Exception {
        ready.countDown();
        startTogether.await();
        try {
            bookingService.saveBooking(
                    request(null, vehicleId, start, start.plusDays(3)), CUSTOMER_ID, false);
            return true;
        } catch (BookingException ex) {
            return false;
        }
    }

    private Booking saveBooking(Long userId, Long vehicleId, LocalDate start, int days) {
        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setVehicleId(vehicleId);
        booking.setStartDate(start);
        booking.setEndDate(start.plusDays(days));
        booking.setStatus("CONFIRMED");
        booking.setTotalAmount(75.0 * days);
        return bookingRepository.saveAndFlush(booking);
    }

    private BookingRequest request(Long userId, Long vehicleId, LocalDate start, LocalDate end) {
        return new BookingRequest(userId, vehicleId, "City Center", "Airport Hub", 2, null, start, end);
    }

    private Long newTestVehicleId() {
        Long vehicleId = 8_000_000_000_000L + System.nanoTime() % 1_000_000_000L;
        testVehicleIds.add(vehicleId);
        return vehicleId;
    }

    static class StubUserClient implements UserClient {

        @Override
        public UserResponse getUserById(Long id) {
            UserResponse user = new UserResponse();
            user.setId(id);
            user.setEmail("user-" + id + "@example.com");
            return user;
        }
    }

    static class StubVehicleClient implements VehicleClient {

        private final Map<Long, String> statuses = new ConcurrentHashMap<>();
        private final Map<Long, Long> assignedDrivers = new ConcurrentHashMap<>();
        private final Map<Long, Long> assignedTrips = new ConcurrentHashMap<>();
        private final Set<Long> notFoundIds = ConcurrentHashMap.newKeySet();
        private final AtomicBoolean failNextStatusUpdate = new AtomicBoolean();
        private final AtomicInteger statusUpdates = new AtomicInteger();

        @Override
        public VehicleResponse getVehicleById(Long id) {
            if (notFoundIds.contains(id)) {
                throw new ResourceNotFoundException("Vehicle not found with id: " + id);
            }
            VehicleResponse vehicle = new VehicleResponse();
            vehicle.setId(id);
            vehicle.setStatus(statuses.getOrDefault(id, "AVAILABLE"));
            vehicle.setPricePerDay(75.0);
            vehicle.setPricePerKm(12.0);
            vehicle.setSeatingCapacity(5);
            vehicle.setAssignedDriverId(assignedDrivers.get(id));
            vehicle.setCurrentTripBookingId(assignedTrips.get(id));
            return vehicle;
        }

        @Override
        public VehicleResponse updateVehicleStatus(Long id, String status) {
            if (failNextStatusUpdate.compareAndSet(true, false)) {
                throw new DownstreamServiceException("Vehicle Service unavailable in test");
            }
            statuses.put(id, status);
            statusUpdates.incrementAndGet();
            VehicleResponse vehicle = getVehicleById(id);
            vehicle.setStatus(status);
            return vehicle;
        }

        @Override
        public VehicleResponse assignTrip(Long id, Long bookingId) {
            if (bookingId == null) {
                assignedTrips.remove(id);
            } else {
                assignedTrips.put(id, bookingId);
            }
            return getVehicleById(id);
        }

        void failNextStatusUpdate() {
            failNextStatusUpdate.set(true);
        }

        String status(Long vehicleId) {
            return statuses.getOrDefault(vehicleId, "AVAILABLE");
        }

        void setStatusForTest(Long vehicleId, String status) {
            statuses.put(vehicleId, status);
        }

        void setAssignedDriverForTest(Long vehicleId, Long driverId) {
            assignedDrivers.put(vehicleId, driverId);
        }

        Long assignedTrip(Long vehicleId) {
            return assignedTrips.get(vehicleId);
        }

        void throwNotFoundFor(Long vehicleId) {
            notFoundIds.add(vehicleId);
        }
    }
}
