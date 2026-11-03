package com.klef.soa.sdp.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.klef.soa.sdp.client.BookingClient;
import com.klef.soa.sdp.dto.BookingDTO;
import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UserBookingsResponse;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.entity.User;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.exception.UnauthorizedException;
import com.klef.soa.sdp.repository.UserRepository;
import com.klef.soa.sdp.security.JwtUtil;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private BookingClient bookingClient;

    @Override
    public UserResponse saveUser(UserRequest request) {
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .contact(request.getContact())
                .role("CUSTOMER")
                .build();

        User savedUser = repository.save(user);

        return mapToResponse(savedUser);
    }

    @Override
    public List<UserResponse> getAllUsers() {
        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public UserResponse getUserById(Long id, String requesterEmail, boolean administrator) {
        User user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id : " + id));
        if (!administrator && !user.getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("Customers can only access their own profile");
        }
        return mapToResponse(user);
    }

    @Override
    public UserResponse getProfile(String email) {
        User user = repository.findByEmail(email)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User profile not found for email: " + email
                    )
                );

        return mapToResponse(user);
    }

    @Override
    public UserBookingsResponse getUserWithBookings(String email) {
        User user = repository.findByEmail(email)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User profile not found for email: " + email
                    )
                );

        List<BookingDTO> bookings = bookingClient.getBookingsByUserId(user.getId());
        return mapToUserBookingsResponse(user, bookings);
    }

    @Override
    public UserBookingsResponse getUserWithBookingsById(Long id) {
        User user = repository.findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found with id : " + id
                    )
                );

        List<BookingDTO> bookings = bookingClient.getBookingsByUserId(user.getId());
        return mapToUserBookingsResponse(user, bookings);
    }

    @Override
    public UserResponse updateProfile(String email, UserRequest request) {
        User user = repository.findByEmail(email)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User profile not found for email: " + email
                    )
                );

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName());
        }
        if (request.getContact() != null && !request.getContact().isBlank()) {
            user.setContact(request.getContact());
        }
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User updatedUser = repository.save(user);
        return mapToResponse(updatedUser);
    }

    @Override
    public UserResponse updateUser(Long id, UserRequest request) {
        User user = repository.findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found with id : " + id
                    )
                );

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(
            passwordEncoder.encode(request.getPassword())
        );
        user.setContact(request.getContact());
        if (request.getRole() != null && !request.getRole().isBlank()) {
            String role = request.getRole().trim().toUpperCase();
            if (role.startsWith("ROLE_")) {
                role = role.substring(5);
            }
            user.setRole(role);
        }

        User updatedUser = repository.save(user);

        return mapToResponse(updatedUser);
    }

    @Override
    public void deleteUser(Long id) {
        User user = repository.findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found with id : " + id
                    )
                );

        repository.delete(user);
    }

    @Override
    public UserResponse userLogin(LoginRequest request) {
        User user = repository.findByEmail(request.getEmail())
                .orElseThrow(() ->
                    new UnauthorizedException(
                        "Invalid Email or Password"
                    )
                );

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new UnauthorizedException(
                "Invalid Email or Password"
            );
        }

        String token = jwtUtil.generateToken(user);

        return mapToResponseWithToken(user, token);
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = repository.findByEmail(username)
                .orElseThrow(() ->
                    new UsernameNotFoundException(
                        "User not found with email: " + username
                    )
                );

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .authorities(
                    new SimpleGrantedAuthority(
                        "ROLE_" + user.getRole()
                    )
                )
                .build();
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .build();
    }

    private UserResponse mapToResponseWithToken(User user, String token) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .token(token)
                .build();
    }

    private UserBookingsResponse mapToUserBookingsResponse(User user, List<BookingDTO> bookings) {
        return UserBookingsResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .bookings(bookings != null ? bookings : List.of())
                .build();
    }
}
