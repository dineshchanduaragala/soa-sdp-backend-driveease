package com.klef.soa.sdp.security;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {

            String token = authHeader.substring(7).trim();

            try {

                if (jwtUtil.validateToken(token)) {

                    String username =
                            jwtUtil.extractUsername(token);

                    List<GrantedAuthority> authorities =
                            jwtUtil.extractAuthorities(token);

                    if (username != null
                            && SecurityContextHolder
                                    .getContext()
                                    .getAuthentication() == null) {

                        UsernamePasswordAuthenticationToken
                                authToken =
                                new UsernamePasswordAuthenticationToken(
                                        username,
                                        null,
                                        authorities);

                        authToken.setDetails(
                                new WebAuthenticationDetailsSource()
                                        .buildDetails(request));

                        SecurityContextHolder
                                .getContext()
                                .setAuthentication(authToken);
                    }
                }

            } catch (Exception e) {
                logger.warn(
                        "JWT authentication failed: "
                                + e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }
}
