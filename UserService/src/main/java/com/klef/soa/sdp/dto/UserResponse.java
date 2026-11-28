package com.klef.soa.sdp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private String contact;
    private String role;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String licenseNumber;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String driverStatus;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String token;
}
