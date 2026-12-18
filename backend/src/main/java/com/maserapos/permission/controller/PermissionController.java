package com.maserapos.permission.controller;

import com.maserapos.permission.dto.PermissionResponse;
import com.maserapos.permission.dto.RolePermissionsRequest;
import com.maserapos.permission.dto.RolePermissionsResponse;
import com.maserapos.permission.dto.UserPermissionsRequest;
import com.maserapos.permission.dto.UserPermissionsResponse;
import com.maserapos.permission.service.PermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PermissionController {
    private final PermissionService permissionService;

    @GetMapping("/api/permissions")
    @PreAuthorize("@authz.has('PERMISSION_READ')")
    public ResponseEntity<List<PermissionResponse>> getCatalog() {
        return ResponseEntity.ok(permissionService.getCatalog());
    }

    @GetMapping("/api/roles/{uuid}/permissions")
    @PreAuthorize("@authz.has('ROLE_READ')")
    public ResponseEntity<RolePermissionsResponse> getRolePermissions(@PathVariable UUID uuid) {
        return ResponseEntity.ok(permissionService.getRolePermissions(uuid));
    }

    @PutMapping("/api/roles/{uuid}/permissions")
    @PreAuthorize("@authz.has('ROLE_PERMISSION_MANAGE')")
    public ResponseEntity<RolePermissionsResponse> setRolePermissions(
            @PathVariable UUID uuid, @RequestBody @Valid RolePermissionsRequest request) {
        return ResponseEntity.ok(permissionService.setRolePermissions(uuid, request));
    }

    @GetMapping("/api/users/{uuid}/permissions")
    @PreAuthorize("@authz.has('USER_READ')")
    public ResponseEntity<UserPermissionsResponse> getUserPermissions(@PathVariable UUID uuid) {
        return ResponseEntity.ok(permissionService.getUserPermissions(uuid));
    }

    @PutMapping("/api/users/{uuid}/permissions")
    @PreAuthorize("@authz.has('USER_PERMISSION_MANAGE')")
    public ResponseEntity<UserPermissionsResponse> setUserPermissions(
            @PathVariable UUID uuid, @RequestBody @Valid UserPermissionsRequest request) {
        return ResponseEntity.ok(permissionService.setUserPermissions(uuid, request));
    }
}
