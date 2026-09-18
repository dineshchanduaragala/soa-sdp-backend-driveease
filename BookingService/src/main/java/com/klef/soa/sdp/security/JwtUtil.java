package com.klef.soa.sdp.security;

import java.security.Key;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    public String generateToken(
            String username,
            String role) {

        String roleWithPrefix =
                role.startsWith("ROLE_")
                ? role
                : "ROLE_" + role;

        return Jwts.builder()
                .setSubject(username)
                .claim("role", roleWithPrefix)
                .setIssuedAt(new Date())
                .setExpiration(
                        new Date(
                            System.currentTimeMillis()
                            + expiration))
                .setId(UUID.randomUUID().toString())
                .signWith(
                        getSigningKey(),
                        SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractUsername(String token) {
        return getClaims(token).getSubject();
    }

    public String extractRole(String token) {

        Claims claims = getClaims(token);

        Object roleObj = claims.get("role");

        if (roleObj != null) {
            return roleObj.toString();
        }

        Object rolesObj = claims.get("roles");

        if (rolesObj != null) {
            return rolesObj.toString();
        }

        return "ROLE_CUSTOMER";
    }

    public List<GrantedAuthority> extractAuthorities(
            String token) {

        String role = extractRole(token);

        List<GrantedAuthority> authorities =
                new ArrayList<>();

        if (role != null && !role.isBlank()) {

            if (!role.startsWith("ROLE_")) {
                role = "ROLE_" + role;
            }

            authorities.add(
                    new SimpleGrantedAuthority(role));
        }

        return authorities;
    }

    public boolean validateToken(String token) {

        try {
            return !isTokenExpired(token);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isTokenExpired(String token) {

        return getClaims(token)
                .getExpiration()
                .before(new Date());
    }

    private Claims getClaims(String token) {

        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .setAllowedClockSkewSeconds(60)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Key getSigningKey() {

        return Keys.hmacShaKeyFor(
                secret.getBytes());
    }
}
