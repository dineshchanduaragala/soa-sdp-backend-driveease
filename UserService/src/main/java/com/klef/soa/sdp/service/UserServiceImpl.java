package com.klef.soa.sdp.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.client.BookingClient;
import com.klef.soa.sdp.dto.AdminUserUpdateRequest;
import com.klef.soa.sdp.dto.BookingDTO;
import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UpdateProfileRequest;
import com.klef.soa.sdp.dto.UserBookingsResponse;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.entity.User;
import com.klef.soa.sdp.exception.DuplicateResourceException;
import com.klef.soa.sdp.exception.InvalidRequestException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.exception.UnauthorizedException;
import com.klef.soa.sdp.repository.UserRepository;
import com.klef.soa.sdp.security.JwtUtil;

@Service
public class UserServiceImpl implements UserService {

    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "CUSTOMER", "DRIVER");

    @Autowired
    private UserRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private BookingClient bookingClient;

    @Override
    @Transactional
    public UserResponse saveUser(UserRequest request) {
        return createAccount(request, "CUSTOMER");
    }

    @Override
    @Transactional
    public UserResponse saveDriver(UserRequest request) {
        return createAccount(request, "DRIVER");
    }

    private UserResponse createAccount(UserRequest request, String assignedRole) {
        if (repository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email is already registered: " + request.getEmail());
        }
        if (repository.existsByContact(request.getContact())) {
            throw new DuplicateResourceException("Contact number is already registered: " + request.getContact());
        }

        String driverStatus = "DRIVER".equals(assignedRole)
                ? (request.getDriverStatus() != null && !request.getDriverStatus().isBlank()
                        ? request.getDriverStatus().trim().toUpperCase()
                        : "AVAILABLE")
                : null;

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .contact(request.getContact())
                .role(assignedRole)
                .licenseNumber("DRIVER".equals(assignedRole) ? request.getLicenseNumber() : null)
                .driverStatus(driverStatus)
                .build();

        User savedUser = repository.save(user);

        return mapToResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllDrivers() {
        return repository.findByRoleIgnoreCase("DRIVER")
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, String requesterEmail, boolean administrator) {
        User user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id : " + id));
        if (!administrator && !user.getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("Customers can only access their own profile");
        }
        return mapToResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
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
    @Transactional
    public UserResponse updateProfile(String email, UserRequest request) {
        UpdateProfileRequest partialRequest = new UpdateProfileRequest(
                request.getName(), request.getContact(), request.getPassword());
        return updateProfile(email, partialRequest);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(String email, UpdateProfileRequest request) {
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
            repository.findByContact(request.getContact())
                    .filter(existing -> !existing.getId().equals(user.getId()))
                    .ifPresent(existing -> {
                        throw new DuplicateResourceException(
                                "Contact number is already registered: " + request.getContact());
                    });
            user.setContact(request.getContact());
        }
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User updatedUser = repository.save(user);
        return mapToResponse(updatedUser);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long id, UserRequest request) {
        AdminUserUpdateRequest adminRequest = new AdminUserUpdateRequest(
                request.getName(),
                request.getEmail(),
                request.getPassword(),
                request.getContact(),
                request.getRole(),
                request.getLicenseNumber(),
                request.getDriverStatus());
        return updateUser(id, adminRequest);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long id, AdminUserUpdateRequest request) {
        User user = repository.findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found with id : " + id
                    )
                );

        repository.findByEmail(request.getEmail())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "Email is already registered: " + request.getEmail());
                });
        repository.findByContact(request.getContact())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "Contact number is already registered: " + request.getContact());
                });

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        user.setContact(request.getContact());
        if (request.getRole() != null && !request.getRole().isBlank()) {
            String role = request.getRole().trim().toUpperCase();
            if (role.startsWith("ROLE_")) {
                role = role.substring(5);
            }
            if (!ALLOWED_ROLES.contains(role)) {
                throw new InvalidRequestException("Unsupported user role: " + request.getRole());
            }
            user.setRole(role);
        }
        if (request.getLicenseNumber() != null) {
            user.setLicenseNumber(request.getLicenseNumber());
        }
        if (request.getDriverStatus() != null && !request.getDriverStatus().isBlank()) {
            user.setDriverStatus(request.getDriverStatus().trim().toUpperCase());
        }

        User updatedUser = repository.save(user);

        return mapToResponse(updatedUser);
    }

    @Override
    @Transactional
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
                .licenseNumber(user.getLicenseNumber())
                .driverStatus(user.getDriverStatus())
                .build();
    }

    private UserResponse mapToResponseWithToken(User user, String token) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .licenseNumber(user.getLicenseNumber())
                .driverStatus(user.getDriverStatus())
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
