package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.server.ResponseStatusException;

import com.klef.soa.sdp.dto.UserResponse;

@FeignClient(name = "user-service", fallback = UserClient.UserClientFallback.class)
public interface UserClient {

    @GetMapping("/user/display/{id}")
    UserResponse getUserById(
            @RequestHeader("Authorization") String authorization,
            @PathVariable("id") Long id);

    @Component
    class UserClientFallback implements UserClient {

        @Override
        public UserResponse getUserById(String authorization, Long id) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "User Service is unavailable; booking was not processed.");
        }
    }
}
