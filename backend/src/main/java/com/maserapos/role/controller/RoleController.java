package com.maserapos.role.controller;

import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import com.maserapos.role.service.RoleService;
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
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class RoleController {
    private final RoleService roleService;

    @PostMapping
    @PreAuthorize("@authz.has('ROLE_CREATE')")
    public ResponseEntity<RoleResponse> createRole(@RequestBody @Valid CreateRoleRequest createRoleRequest) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(roleService.createRole(createRoleRequest));
    }

    @GetMapping("/{uuid}")
    @PreAuthorize("@authz.has('ROLE_READ')")
    public ResponseEntity<RoleResponse> getRole(@PathVariable UUID uuid) {
        return ResponseEntity.ok(roleService.getRole(uuid));
    }

    @GetMapping
    @PreAuthorize("@authz.has('ROLE_READ')")
    public ResponseEntity<Page<RoleResponse>> getRoles(
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return ResponseEntity.ok(roleService.getRoles(pageable));
    }

    @PutMapping("/{uuid}")
    @PreAuthorize("@authz.has('ROLE_UPDATE')")
    public ResponseEntity<RoleResponse> updateRole(
            @PathVariable UUID uuid,
            @RequestBody @Valid UpdateRoleRequest updateRoleRequest) {
        return ResponseEntity.ok(roleService.updateRole(uuid, updateRoleRequest));
    }

    @DeleteMapping("/{uuid}")
    @PreAuthorize("@authz.has('ROLE_DELETE')")
    public ResponseEntity<Void> deleteRole(@PathVariable UUID uuid) {
        roleService.deleteRole(uuid);
        return ResponseEntity.noContent().build();
    }
}
