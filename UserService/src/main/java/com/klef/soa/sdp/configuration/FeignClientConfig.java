package com.klef.soa.sdp.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.klef.soa.sdp.exception.InvalidRequestException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;

import feign.FeignException;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import feign.codec.ErrorDecoder;
import jakarta.servlet.http.HttpServletRequest;

@Configuration
public class FeignClientConfig {

    /**
     * Propagate the incoming Authorization header (JWT Bearer Token)
     * to downstream microservices (e.g. Booking Service) via OpenFeign.
     */
    @Bean
    public RequestInterceptor requestInterceptor() {
        return new RequestInterceptor() {
            @Override
            public void apply(RequestTemplate template) {
                ServletRequestAttributes attributes =
                        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attributes != null) {
                    HttpServletRequest request = attributes.getRequest();
                    String authHeader = request.getHeader("Authorization");
                    if (authHeader != null && !authHeader.isBlank()) {
                        template.header("Authorization", authHeader);
                    }
                }
            }
        };
    }

    @Bean
    public ErrorDecoder feignErrorDecoder() {
        return (methodKey, response) -> switch (response.status()) {
            case 404 -> new ResourceNotFoundException(
                    "Requested resource was not found in downstream service (" + methodKey + ")");
            case 400 -> new InvalidRequestException(
                    "Invalid request rejected by downstream service (" + methodKey + ")");
            case 403 -> new AccessDeniedException(
                    "Access denied by downstream service (" + methodKey + ")");
            default -> FeignException.errorStatus(methodKey, response);
        };
    }
}
