package com.maserapos.role.service.impl;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.dto.UpdateRoleRequest;
import com.maserapos.role.entity.Role;
import com.maserapos.role.mapper.RoleMapper;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.role.service.RoleService;
import com.maserapos.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Şirket bulunamadı."));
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
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu role atanmış kullanıcılar var, silinemez.");
        }
        roleRepository.delete(role);
    }

    private Role findRole(UUID uuid) {
        return roleRepository.findById(uuid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol bulunamadı."));
    }

    private ResponseStatusException nameConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Bu şirkette aynı isimde bir rol zaten var.");
    }
}
