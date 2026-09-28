package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.klef.soa.sdp.dto.UserResponse;

@FeignClient(name = "user-service", fallback = UserClient.UserClientFallback.class)
public interface UserClient {

    @GetMapping("/user/display/{id}")
    UserResponse getUserById(@PathVariable("id") Long id);

    @Component
    class UserClientFallback implements UserClient {

        @Override
        public UserResponse getUserById(Long id) {
            System.err.println("Circuit Breaker Fallback: User Service unreachable or user not found for getUserById(" + id + ")");
            return null;
        }
    }
}
