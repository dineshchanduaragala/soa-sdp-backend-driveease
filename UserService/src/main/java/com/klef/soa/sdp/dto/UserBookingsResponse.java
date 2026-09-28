package com.klef.soa.sdp.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserBookingsResponse {

    private Long id;
    private String name;
    private String email;
    private String contact;
    private String role;
    private List<BookingDTO> bookings;
}
