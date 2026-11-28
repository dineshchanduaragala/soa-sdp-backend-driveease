package com.klef.soa.sdp.service;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetails;

import com.klef.soa.sdp.dto.AdminUserUpdateRequest;
import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UpdateProfileRequest;
import com.klef.soa.sdp.dto.UserBookingsResponse;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;

public interface UserService {

    UserResponse saveUser(UserRequest request);

    UserResponse saveDriver(UserRequest request);

    List<UserResponse> getAllUsers();

    List<UserResponse> getAllDrivers();

    UserResponse getUserById(Long id, String requesterEmail, boolean administrator);

    UserResponse getProfile(String email);

    UserBookingsResponse getUserWithBookings(String email);

    UserBookingsResponse getUserWithBookingsById(Long id);

    UserResponse updateProfile(String email, UserRequest request);

    UserResponse updateProfile(String email, UpdateProfileRequest request);

    UserResponse updateUser(Long id, UserRequest request);

    UserResponse updateUser(Long id, AdminUserUpdateRequest request);

    void deleteUser(Long id);

    UserResponse userLogin(LoginRequest request);

    UserDetails loadUserByUsername(String username);
}
