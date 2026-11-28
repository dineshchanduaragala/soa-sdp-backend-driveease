package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.klef.soa.sdp.dto.BookingDTO;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.InvalidRequestException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;

import java.util.List;

@FeignClient(name = "booking-service", fallbackFactory = BookingClient.BookingClientFallbackFactory.class)
public interface BookingClient {

    @GetMapping("/booking/displaybyuser")
    List<BookingDTO> getBookingsByUserId(@RequestParam("userid") Long userId);

    @Component
    class BookingClientFallbackFactory implements FallbackFactory<BookingClient> {

        @Override
        public BookingClient create(Throwable cause) {
            return userId -> {
                if (cause instanceof ResourceNotFoundException
                        || cause instanceof InvalidRequestException
                        || cause instanceof AccessDeniedException) {
                    throw (RuntimeException) cause;
                }
                throw new DownstreamServiceException(
                        "Booking Service is unavailable; booking history could not be loaded.");
            };
        }
    }
}
