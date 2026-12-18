package com.maserapos.user.service.impl;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.service.AuditLogService;
import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.permission.service.PermissionService;
import com.maserapos.role.entity.Role;
import com.maserapos.role.exception.OwnerProtectedException;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.validation.AllowedSortProperties;
import com.maserapos.user.dto.UpdateUserRequest;
import com.maserapos.user.dto.UserResponse;
import com.maserapos.user.entity.User;
import com.maserapos.user.exception.DuplicateUsernameException;
import com.maserapos.user.exception.InvalidCreatorException;
import com.maserapos.user.exception.InvalidUserRoleException;
import com.maserapos.user.exception.SelfDeactivationException;
import com.maserapos.user.exception.SelfPasswordUpdateException;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUserService;
    private final PermissionService permissionService;
    private final AuditLogService auditLogService;

    // Sıralamaya izin verilen alanlar (password gibi hassas alanlar bilerek yok).
    static final Set<String> SORTABLE_FIELDS = Set.of("username", "isActive", "createdAt", "updatedAt");

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        return create(
                currentUserService.getCurrentCompanyUuid(),
                currentUserService.getCurrentUserUuid(),
                request,
                false);
    }

    // Yalnızca şirket onboarding'i içindir: ilk kullanıcıya OWNER rolü verebilen tek yol budur.
    @Override
    @Transactional
    public UserResponse createUserForCompany(UUID companyUuid, UUID createdByUuid, CreateUserRequest request) {
        return create(companyUuid, createdByUuid, request, true);
    }

    private UserResponse create(UUID companyUuid, UUID createdByUuid, CreateUserRequest request, boolean allowOwnerRole) {
        Company company = companyRepository.findById(companyUuid)
                .orElseThrow(UserCompanyNotFoundException::new);
        String username = request.username().trim();

        if (userRepository.existsByCompany_UuidAndUsernameIgnoreCase(company.getUuid(), username)) {
            throw usernameConflict();
        }

        User user = new User();
        user.setCompany(company);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        Role role = findRoleOfCompany(request.roleUuid(), company.getUuid());
        if (!allowOwnerRole) {
            rejectOwnerRole(role);
            permissionService.requireActorCanAssignRole(role.getUuid());
        } else if (role.isOwner() && userRepository.existsByRole_Uuid(role.getUuid())) {
            throw OwnerProtectedException.alreadyExists();
        }
        user.setRole(role);

        if (createdByUuid != null) {
            User creator = userRepository.findById(createdByUuid)
                    .orElseThrow(UserNotFoundException::new);
            if (!creator.getCompany().getUuid().equals(company.getUuid())) {
                throw new InvalidCreatorException();
            }
            user.setCreatedBy(creator);
        }
        User savedUser = userRepository.save(user);
        auditLogService.record(companyUuid, createdByUuid, AuditAction.USER_CREATED, AuditEntityType.USER,
                savedUser.getUuid(), Map.of("roleUuid", role.getUuid(), "roleName", role.getName()));
        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUser(UUID uuid) {
        return userMapper.toResponse(findUser(uuid));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(Boolean isActive, Pageable pageable) {
        AllowedSortProperties.require(pageable, SORTABLE_FIELDS);
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("company").get("uuid"), companyUuid));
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
        rejectOwnerAccount(user);
        boolean passwordChanged = request.password() != null && !request.password().isBlank();
        if (passwordChanged && uuid.equals(currentUserService.getCurrentUserUuid())) {
            throw new SelfPasswordUpdateException();
        }
        permissionService.requireActorCanManageUser(uuid);
        UUID companyUuid = user.getCompany().getUuid();
        String username = request.username().trim();

        if (userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyUuid, username, uuid)) {
            throw usernameConflict();
        }

        Role role = findRoleOfCompany(request.roleUuid(), companyUuid);
        Role previousRole = user.getRole();
        boolean roleChanged = !role.getUuid().equals(previousRole.getUuid());
        if (roleChanged) {
            rejectOwnerRole(role);
            permissionService.requireActorCanAssignRole(role.getUuid());
        }
        boolean usernameChanged = !username.equals(user.getUsername());
        user.setUsername(username);
        user.setRole(role);
        if (passwordChanged) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        User savedUser = userRepository.saveAndFlush(user);
        if (passwordChanged) {
            userRepository.incrementTokenVersion(uuid);
        }
        if (roleChanged) {
            auditLogService.record(AuditAction.USER_ROLE_CHANGED, AuditEntityType.USER, uuid,
                    Map.of("fromRoleUuid", previousRole.getUuid(), "fromRoleName", previousRole.getName(),
                            "toRoleUuid", role.getUuid(), "toRoleName", role.getName()));
        }
        if (usernameChanged || passwordChanged) {
            // Değerler yazılmaz, yalnızca neyin değiştiği kaydedilir.
            auditLogService.record(AuditAction.USER_UPDATED, AuditEntityType.USER, uuid,
                    Map.of("usernameChanged", usernameChanged, "passwordChanged", passwordChanged));
        }
        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional
    public void deleteUser(UUID uuid) {
        User user = findUser(uuid);
        rejectOwnerAccount(user);
        if (uuid.equals(currentUserService.getCurrentUserUuid())) {
            throw new SelfDeactivationException();
        }
        permissionService.requireActorCanManageUser(uuid);
        recordIfActiveChanges(user, false, AuditAction.USER_DEACTIVATED);
        user.setIsActive(false);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public UserResponse activateUser(UUID uuid) {
        User user = findUser(uuid);
        permissionService.requireActorCanManageUser(uuid);
        recordIfActiveChanges(user, true, AuditAction.USER_ACTIVATED);
        user.setIsActive(true);
        return userMapper.toResponse(userRepository.saveAndFlush(user));
    }

    private void recordIfActiveChanges(User user, boolean active, AuditAction action) {
        if (!Boolean.valueOf(active).equals(user.getIsActive())) {
            auditLogService.record(action, AuditEntityType.USER, user.getUuid(), Map.of());
        }
    }

    private User findUser(UUID uuid) {
        return userRepository.findByUuidAndCompany_Uuid(uuid, currentUserService.getCurrentCompanyUuid())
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

    // Sahibin kullanıcı adı da korunur: şirket e-postasıyla giriş "owner" kullanıcı adını arar.
    private void rejectOwnerAccount(User user) {
        if (user.getRole().isOwner()) {
            throw OwnerProtectedException.account();
        }
    }

    private void rejectOwnerRole(Role role) {
        if (role.isOwner()) {
            throw new InvalidUserRoleException("OWNER rolü kullanıcıya atanamaz.");
        }
    }

    private DuplicateUsernameException usernameConflict() {
        return new DuplicateUsernameException();
    }
}
