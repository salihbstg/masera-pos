package com.maserapos.role.service;

import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface RoleService {
    RoleResponse createRole(CreateRoleRequest createRoleRequest);

    RoleResponse getRole(UUID uuid);

    Page<RoleResponse> getRoles(UUID companyUuid, Pageable pageable);

    RoleResponse updateRole(UUID uuid, UpdateRoleRequest updateRoleRequest);

    void deleteRole(UUID uuid);
}
