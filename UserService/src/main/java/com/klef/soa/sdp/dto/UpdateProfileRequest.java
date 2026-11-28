package com.klef.soa.sdp.dto;

import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    private String name;

    @Pattern(
        regexp = "^$|^[6-9]\\d{9}$",
        message = "Invalid Contact Number"
    )
    private String contact;

    private String password;
}
