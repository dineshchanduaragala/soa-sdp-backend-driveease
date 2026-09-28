package com.klef.soa.sdp.client;

import java.util.Collections;
import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.klef.soa.sdp.dto.BookingDTO;

@FeignClient(name = "booking-service", fallback = BookingClient.BookingClientFallback.class)
public interface BookingClient {

    @GetMapping("/booking/displaybyuser")
    List<BookingDTO> getBookingsByUserId(@RequestParam("userid") Long userId);

    @Component
    class BookingClientFallback implements BookingClient {

        @Override
        public List<BookingDTO> getBookingsByUserId(Long userId) {
            System.err.println("Circuit Breaker Fallback: Booking Service unreachable for getBookingsByUserId(" + userId + ")");
            return Collections.emptyList();
        }
    }
}
