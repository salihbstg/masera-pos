package com.maserapos.role.service.impl;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.service.AuditLogService;
import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import com.maserapos.role.entity.Role;
import com.maserapos.role.exception.DuplicateRoleNameException;
import com.maserapos.role.exception.OwnerProtectedException;
import com.maserapos.role.exception.RoleCompanyNotFoundException;
import com.maserapos.role.exception.RoleInUseException;
import com.maserapos.role.exception.RoleNotFoundException;
import com.maserapos.role.mapper.RoleMapper;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.role.service.RoleService;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.validation.AllowedSortProperties;
import com.maserapos.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final RoleMapper roleMapper;
    private final CurrentUserService currentUserService;
    private final AuditLogService auditLogService;

    // Sıralamaya izin verilen alanlar.
    static final Set<String> SORTABLE_FIELDS = Set.of("name");

    @Override
    @Transactional
    public RoleResponse createRole(CreateRoleRequest request) {
        return create(currentUserService.getCurrentCompanyUuid(), currentUserService.getCurrentUserUuid(), request);
    }

    @Override
    @Transactional
    public RoleResponse createRoleForCompany(UUID companyUuid, CreateRoleRequest request) {
        return create(companyUuid, null, request);
    }

    private RoleResponse create(UUID companyUuid, UUID actorUuid, CreateRoleRequest request) {
        Company company = companyRepository.findById(companyUuid)
                .orElseThrow(RoleCompanyNotFoundException::new);
        String name = request.name().trim();

        if (roleRepository.existsByCompany_UuidAndNameIgnoreCase(company.getUuid(), name)) {
            throw nameConflict();
        }

        Role role = new Role();
        role.setCompany(company);
        role.setName(name);
        Role savedRole = roleRepository.save(role);
        auditLogService.record(companyUuid, actorUuid, AuditAction.ROLE_CREATED, AuditEntityType.ROLE,
                savedRole.getUuid(), Map.of("name", name));
        return roleMapper.toResponse(savedRole);
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRole(UUID uuid) {
        return roleMapper.toResponse(findRole(uuid));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RoleResponse> getRoles(Pageable pageable) {
        AllowedSortProperties.require(pageable, SORTABLE_FIELDS);
        return roleRepository.findAllByCompany_Uuid(currentUserService.getCurrentCompanyUuid(), pageable)
                .map(roleMapper::toResponse);
    }

    @Override
    @Transactional
    public RoleResponse updateRole(UUID uuid, UpdateRoleRequest request) {
        Role role = findRole(uuid);
        rejectOwnerRole(role);
        String name = request.name().trim();

        if (roleRepository.existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(role.getCompany().getUuid(), name, uuid)) {
            throw nameConflict();
        }

        String previousName = role.getName();
        role.setName(name);
        rejectOwnerRole(role);
        Role savedRole = roleRepository.saveAndFlush(role);
        if (!name.equals(previousName)) {
            auditLogService.record(AuditAction.ROLE_UPDATED, AuditEntityType.ROLE, uuid,
                    Map.of("from", previousName, "to", name));
        }
        return roleMapper.toResponse(savedRole);
    }

    @Override
    @Transactional
    public void deleteRole(UUID uuid) {
        Role role = findRole(uuid);
        rejectOwnerRole(role);
        if (userRepository.existsByRole_Uuid(uuid)) {
            throw new RoleInUseException();
        }
        roleRepository.delete(role);
        auditLogService.record(AuditAction.ROLE_DELETED, AuditEntityType.ROLE, uuid, Map.of("name", role.getName()));
    }

    private void rejectOwnerRole(Role role) {
        if (role.isOwner()) {
            throw OwnerProtectedException.role();
        }
    }

    private Role findRole(UUID uuid) {
        return roleRepository.findByUuidAndCompany_Uuid(uuid, currentUserService.getCurrentCompanyUuid())
                .orElseThrow(RoleNotFoundException::new);
    }

    private DuplicateRoleNameException nameConflict() {
        return new DuplicateRoleNameException();
    }
}
