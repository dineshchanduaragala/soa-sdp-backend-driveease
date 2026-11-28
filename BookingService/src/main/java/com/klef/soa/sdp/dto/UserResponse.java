package com.klef.soa.sdp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private String contact;
    private String role;
    private String licenseNumber;
    private String driverStatus;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String token;
}
