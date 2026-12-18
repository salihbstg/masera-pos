package com.maserapos.role.service.impl;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import com.maserapos.role.entity.Role;
import com.maserapos.role.exception.DuplicateRoleNameException;
import com.maserapos.role.exception.RoleCompanyNotFoundException;
import com.maserapos.role.exception.RoleInUseException;
import com.maserapos.role.exception.RoleNotFoundException;
import com.maserapos.role.mapper.RoleMapper;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.role.service.RoleService;
import com.maserapos.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final RoleMapper roleMapper;

    @Override
    @Transactional
    public RoleResponse createRole(CreateRoleRequest request) {
        Company company = companyRepository.findById(request.companyUuid())
                .orElseThrow(RoleCompanyNotFoundException::new);
        String name = request.name().trim();

        if (roleRepository.existsByCompany_UuidAndNameIgnoreCase(company.getUuid(), name)) {
            throw nameConflict();
        }

        Role role = new Role();
        role.setCompany(company);
        role.setName(name);
        return roleMapper.toResponse(roleRepository.save(role));
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRole(UUID uuid) {
        return roleMapper.toResponse(findRole(uuid));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RoleResponse> getRoles(UUID companyUuid, Pageable pageable) {
        Page<Role> page = companyUuid == null
                ? roleRepository.findAll(pageable)
                : roleRepository.findAllByCompany_Uuid(companyUuid, pageable);
        return page.map(roleMapper::toResponse);
    }

    @Override
    @Transactional
    public RoleResponse updateRole(UUID uuid, UpdateRoleRequest request) {
        Role role = findRole(uuid);
        String name = request.name().trim();

        if (roleRepository.existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(role.getCompany().getUuid(), name, uuid)) {
            throw nameConflict();
        }

        role.setName(name);
        return roleMapper.toResponse(roleRepository.saveAndFlush(role));
    }

    @Override
    @Transactional
    public void deleteRole(UUID uuid) {
        Role role = findRole(uuid);
        if (userRepository.existsByRole_Uuid(uuid)) {
            throw new RoleInUseException();
        }
        roleRepository.delete(role);
    }

    private Role findRole(UUID uuid) {
        return roleRepository.findById(uuid)
                .orElseThrow(RoleNotFoundException::new);
    }

    private DuplicateRoleNameException nameConflict() {
        return new DuplicateRoleNameException();
    }
}
