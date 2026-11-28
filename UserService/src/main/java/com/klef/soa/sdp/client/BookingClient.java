package com.klef.soa.sdp.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.klef.soa.sdp.dto.BookingDTO;

@FeignClient(name = "booking-service", fallback = BookingClient.BookingClientFallback.class)
public interface BookingClient {

    @GetMapping("/booking/displaybyuser")
    List<BookingDTO> getBookingsByUserId(
            @RequestHeader("Authorization") String authorization,
            @RequestParam("userid") Long userId);

    @Component
    class BookingClientFallback implements BookingClient {

        @Override
        public List<BookingDTO> getBookingsByUserId(String authorization, Long userId) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Booking Service is unavailable; booking history could not be loaded.");
        }
    }
}
