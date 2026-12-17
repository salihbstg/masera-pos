package com.maserapos.user.service;

import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.dto.UpdateUserRequest;
import com.maserapos.user.dto.UserResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface UserService {
    UserResponse createUser(CreateUserRequest createUserRequest);

    UserResponse getUser(UUID uuid);

    Page<UserResponse> getUsers(UUID companyUuid, Boolean isActive, Pageable pageable);

    UserResponse updateUser(UUID uuid, UpdateUserRequest updateUserRequest);

    void deleteUser(UUID uuid);

    UserResponse activateUser(UUID uuid);
}
