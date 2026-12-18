package com.maserapos.role.service;

import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface RoleService {
    RoleResponse createRole(CreateRoleRequest createRoleRequest);

    // Şirket UUID'si açıkça verilir; JWT bulunmayan şirket kayıt akışı için (CompanyService).
    RoleResponse createRoleForCompany(UUID companyUuid, CreateRoleRequest createRoleRequest);

    RoleResponse getRole(UUID uuid);

    Page<RoleResponse> getRoles(Pageable pageable);

    RoleResponse updateRole(UUID uuid, UpdateRoleRequest updateRoleRequest);

    void deleteRole(UUID uuid);
}
