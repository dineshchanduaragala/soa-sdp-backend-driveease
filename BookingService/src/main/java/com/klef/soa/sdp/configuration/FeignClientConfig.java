package com.klef.soa.sdp.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import com.klef.soa.sdp.security.JwtUtil;

@Configuration
public class FeignClientConfig {

    /**
     * Propagate the incoming Authorization header (JWT Bearer Token)
     * to downstream microservices (e.g. Vehicle Service) via OpenFeign.
     */
    @Bean
    public RequestInterceptor requestInterceptor(JwtUtil jwtUtil) {
        return new RequestInterceptor() {
            @Override
            public void apply(RequestTemplate template) {
                if (template.path().startsWith("/vehicle/updatestatus/")) {
                    template.removeHeader(HttpHeaders.AUTHORIZATION);
                    template.header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + jwtUtil.generateToken("booking-service", "SERVICE"));
                    return;
                }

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
}
