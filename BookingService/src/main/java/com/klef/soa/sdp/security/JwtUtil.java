package com.klef.soa.sdp.security;

import java.security.Key;
import java.util.ArrayList;
import java.util.Collection;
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
    private long expiration; // 300000 ms = 5 minutes

    public String generateToken(String username, String role) {
        return generateToken(username, role, null);
    }

    public String generateToken(String username, String role, Long userId) {
        String cleanRole = role != null ? role.trim().toUpperCase() : "CUSTOMER";
        String roleWithPrefix = cleanRole.startsWith("ROLE_") ? cleanRole : "ROLE_" + cleanRole;

        var builder = Jwts.builder()
                .setSubject(username)
                .claim("role", roleWithPrefix)
                .claim("roles", List.of(roleWithPrefix))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .setId(UUID.randomUUID().toString());
        if (userId != null) {
            builder.claim("userId", userId);
        }
        return builder.signWith(getSigningKey(), SignatureAlgorithm.HS256).compact();
    }

    public String extractUsername(String token) {
        return getClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Object userId = getClaims(token).get("userId");
        return userId instanceof Number number ? number.longValue() : null;
    }

    public List<GrantedAuthority> extractAuthorities(String token) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        Claims claims = getClaims(token);

        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof Collection<?> roleList) {
            for (Object r : roleList) {
                if (r != null) {
                    String roleStr = r.toString().trim().toUpperCase();
                    if (!roleStr.startsWith("ROLE_")) {
                        roleStr = "ROLE_" + roleStr;
                    }
                    authorities.add(new SimpleGrantedAuthority(roleStr));
                }
            }
        }

        if (authorities.isEmpty()) {
            Object roleObj = claims.get("role");
            if (roleObj != null) {
                String roleStr = roleObj.toString().trim().toUpperCase();
                if (!roleStr.startsWith("ROLE_")) {
                    roleStr = "ROLE_" + roleStr;
                }
                authorities.add(new SimpleGrantedAuthority(roleStr));
            } else {
                authorities.add(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
            }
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
        return getClaims(token).getExpiration().before(new Date());
    }

    public Claims getClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .setAllowedClockSkewSeconds(60)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }
}
