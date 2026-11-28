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
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.klef.soa.sdp.entity.User;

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

    public String generateToken(UserDetails userDetails) {
        String role = userDetails.getAuthorities()
                .iterator()
                .next()
                .getAuthority();

        String roleWithPrefix = role.startsWith("ROLE_") ? role : "ROLE_" + role;

        return Jwts.builder()
                .setSubject(userDetails.getUsername())
                .claim("role", roleWithPrefix)
                .claim("roles", List.of(roleWithPrefix))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .setId(UUID.randomUUID().toString())
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String generateToken(User user) {
        String rawRole = user.getRole() != null ? user.getRole().trim().toUpperCase() : "CUSTOMER";
        String roleWithPrefix = rawRole.startsWith("ROLE_") ? rawRole : "ROLE_" + rawRole;

        return Jwts.builder()
                .setSubject(user.getEmail())
                .claim("userId", user.getId())
                .claim("name", user.getName())
                .claim("email", user.getEmail())
                .claim("role", roleWithPrefix)
                .claim("roles", List.of(roleWithPrefix))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .setId(UUID.randomUUID().toString())
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String generateToken(String email, String role) {
        User user = User.builder()
                .email(email)
                .name("DriveEase User")
                .role(role)
                .build();
        return generateToken(user);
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
        if (rolesObj instanceof Collection<?> roleList) {
            for (Object item : roleList) {
                if (item != null) {
                    return item.toString();
                }
            }
        }
        return "ROLE_CUSTOMER";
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
            String role = extractRole(token);
            if (role != null && !role.isBlank()) {
                String normalized = role.trim().toUpperCase();
                if (!normalized.startsWith("ROLE_")) {
                    normalized = "ROLE_" + normalized;
                }
                authorities.add(new SimpleGrantedAuthority(normalized));
            }
        }
        return authorities;
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    public boolean validateToken(String token) {
        try {
            return !isTokenExpired(token);
        } catch (Exception e) {
            return false;
        }
    }

    public long getExpirationMillis() {
        return expiration;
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