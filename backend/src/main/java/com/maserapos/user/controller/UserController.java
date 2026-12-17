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
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@RequestBody @Valid CreateUserRequest createUserRequest) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(userService.createUser(createUserRequest));
    }

    @GetMapping("/{uuid}")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID uuid) {
        return ResponseEntity.ok(userService.getUser(uuid));
    }

    @GetMapping
    public ResponseEntity<Page<UserResponse>> getUsers(
            @RequestParam(required = false) UUID companyUuid,
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(size = 20, sort = "username") Pageable pageable) {
        return ResponseEntity.ok(userService.getUsers(companyUuid, isActive, pageable));
    }

    @PutMapping("/{uuid}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable UUID uuid,
            @RequestBody @Valid UpdateUserRequest updateUserRequest) {
        return ResponseEntity.ok(userService.updateUser(uuid, updateUserRequest));
    }

    @PatchMapping("/{uuid}/activate")
    public ResponseEntity<UserResponse> activateUser(@PathVariable UUID uuid) {
        return ResponseEntity.ok(userService.activateUser(uuid));
    }

    @DeleteMapping("/{uuid}")
    public ResponseEntity<Void> deleteUser(@PathVariable UUID uuid) {
        userService.deleteUser(uuid);
        return ResponseEntity.noContent().build();
    }
}
