package com.maserapos.user.controller;

import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.dto.UpdateUserRequest;
import com.maserapos.user.dto.UserResponse;
import com.maserapos.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping
    @PreAuthorize("@authz.has('USER_CREATE')")
    public ResponseEntity<UserResponse> createUser(@RequestBody @Valid CreateUserRequest createUserRequest) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(userService.createUser(createUserRequest));
    }

    @GetMapping("/{uuid}")
    @PreAuthorize("@authz.has('USER_READ')")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID uuid) {
        return ResponseEntity.ok(userService.getUser(uuid));
    }

    @GetMapping
    @PreAuthorize("@authz.has('USER_READ')")
    public ResponseEntity<Page<UserResponse>> getUsers(
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(size = 20, sort = "username") Pageable pageable) {
        return ResponseEntity.ok(userService.getUsers(isActive, pageable));
    }

    @PutMapping("/{uuid}")
    @PreAuthorize("@authz.has('USER_UPDATE')")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable UUID uuid,
            @RequestBody @Valid UpdateUserRequest updateUserRequest) {
        return ResponseEntity.ok(userService.updateUser(uuid, updateUserRequest));
    }

    @PatchMapping("/{uuid}/activate")
    @PreAuthorize("@authz.has('USER_ACTIVATE')")
    public ResponseEntity<UserResponse> activateUser(@PathVariable UUID uuid) {
        return ResponseEntity.ok(userService.activateUser(uuid));
    }

    @DeleteMapping("/{uuid}")
    @PreAuthorize("@authz.has('USER_DEACTIVATE')")
    public ResponseEntity<Void> deleteUser(@PathVariable UUID uuid) {
        userService.deleteUser(uuid);
        return ResponseEntity.noContent().build();
    }
}
