package com.maserapos.user.service.impl;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.entity.Role;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.dto.UpdateUserRequest;
import com.maserapos.user.dto.UserResponse;
import com.maserapos.user.entity.User;
import com.maserapos.user.exception.DuplicateUsernameException;
import com.maserapos.user.exception.InvalidCreatorException;
import com.maserapos.user.exception.InvalidUserRoleException;
import com.maserapos.user.exception.UserCompanyNotFoundException;
import com.maserapos.user.exception.UserNotFoundException;
import com.maserapos.user.exception.UserRoleNotFoundException;
import com.maserapos.user.mapper.UserMapper;
import com.maserapos.user.repository.UserRepository;
import com.maserapos.user.service.UserService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        Company company = companyRepository.findById(request.companyUuid())
                .orElseThrow(UserCompanyNotFoundException::new);
        String username = request.username().trim();

        if (userRepository.existsByCompany_UuidAndUsernameIgnoreCase(company.getUuid(), username)) {
            throw usernameConflict();
        }

        User user = new User();
        user.setCompany(company);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(findRoleOfCompany(request.roleUuid(), company.getUuid()));

        if (request.createdByUuid() != null) {
            User creator = findUser(request.createdByUuid());
            if (!creator.getCompany().getUuid().equals(company.getUuid())) {
                throw new InvalidCreatorException();
            }
            user.setCreatedBy(creator);
        }
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUser(UUID uuid) {
        return userMapper.toResponse(findUser(uuid));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(UUID companyUuid, Boolean isActive, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (companyUuid != null) {
                predicates.add(cb.equal(root.get("company").get("uuid"), companyUuid));
            }
            if (isActive != null) {
                predicates.add(cb.equal(root.get("isActive"), isActive));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable).map(userMapper::toResponse);
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID uuid, UpdateUserRequest request) {
        User user = findUser(uuid);
        UUID companyUuid = user.getCompany().getUuid();
        String username = request.username().trim();

        if (userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyUuid, username, uuid)) {
            throw usernameConflict();
        }

        user.setUsername(username);
        user.setRole(findRoleOfCompany(request.roleUuid(), companyUuid));
        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        return userMapper.toResponse(userRepository.saveAndFlush(user));
    }

    @Override
    @Transactional
    public void deleteUser(UUID uuid) {
        User user = findUser(uuid);
        user.setIsActive(false);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public UserResponse activateUser(UUID uuid) {
        User user = findUser(uuid);
        user.setIsActive(true);
        return userMapper.toResponse(userRepository.saveAndFlush(user));
    }

    private User findUser(UUID uuid) {
        return userRepository.findById(uuid)
                .orElseThrow(UserNotFoundException::new);
    }

    private Role findRoleOfCompany(UUID roleUuid, UUID companyUuid) {
        Role role = roleRepository.findById(roleUuid)
                .orElseThrow(UserRoleNotFoundException::new);
        if (role.getCompany() == null || !role.getCompany().getUuid().equals(companyUuid)) {
            throw new InvalidUserRoleException();
        }
        return role;
    }

    private DuplicateUsernameException usernameConflict() {
        return new DuplicateUsernameException();
    }
}
