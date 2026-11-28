package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.exception.BookingException;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;

@FeignClient(name = "user-service", fallbackFactory = UserClient.UserClientFallbackFactory.class)
public interface UserClient {

    @GetMapping("/user/display/{id}")
    UserResponse getUserById(@PathVariable("id") Long id);

    @Component
    class UserClientFallbackFactory implements FallbackFactory<UserClient> {

        @Override
        public UserClient create(Throwable cause) {
            return id -> {
                if (cause instanceof ResourceNotFoundException
                        || cause instanceof BookingException
                        || cause instanceof AccessDeniedException) {
                    throw (RuntimeException) cause;
                }
                throw new DownstreamServiceException("User Service is unavailable; booking was not processed.");
            };
        }
    }
}
