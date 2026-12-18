package com.maserapos.user.service;

import com.maserapos.audit.service.AuditLogService;
import com.maserapos.permission.service.PermissionService;
import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.entity.Role;
import com.maserapos.role.exception.OwnerProtectedException;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.security.authentication.CurrentUserService;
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
import com.maserapos.user.mapper.UserMapperImpl;
import com.maserapos.user.repository.UserRepository;
import com.maserapos.user.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private AuditLogService auditLogService;

    // Gerçek bileşenler: mapper ve BCrypt encoder mock'lanmaz.
    private final UserMapper userMapper = new UserMapperImpl();
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserServiceImpl service;

    private final UUID companyUuid = UUID.randomUUID();
    private final UUID roleUuid = UUID.randomUUID();
    private Company company;
    private Role role;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(userRepository, companyRepository, roleRepository, userMapper, passwordEncoder, currentUserService, permissionService, auditLogService);
        company = new Company();
        company.setUuid(companyUuid);
        role = new Role();
        role.setUuid(roleUuid);
        role.setCompany(company);
        role.setName("waiter");
    }

    // Kimliği doğrulanmış kullanıcının şirketi (JWT companyId claim'i) = companyUuid.
    private void authenticatedInCompany() {
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(companyUuid);
    }

    private User existingUser(UUID uuid, Company userCompany, String username) {
        User user = new User();
        user.setUuid(uuid);
        user.setCompany(userCompany);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("oldPassword1"));
        user.setRole(role);
        user.setIsActive(true);
        return user;
    }

    private Company otherCompany() {
        Company other = new Company();
        other.setUuid(UUID.randomUUID());
        return other;
    }

    private void stubCreateHappyPath() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUuid(UUID.randomUUID());
            return u;
        });
    }

    // ---------- createUser ----------

    @Test
    void createUser_validRequest_returnsResponseWithCompanyAndRoleInfo() {
        stubCreateHappyPath();

        UserResponse response = service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid));

        assertThat(response.uuid()).isNotNull();
        assertThat(response.companyUuid()).isEqualTo(companyUuid);
        assertThat(response.username()).isEqualTo("ali");
        assertThat(response.roleUuid()).isEqualTo(roleUuid);
        assertThat(response.roleName()).isEqualTo("waiter");
        assertThat(response.createdByUuid()).isNull();
    }

    @Test
    void createUser_validRequest_storesBcryptHashInsteadOfPlainPassword() {
        stubCreateHappyPath();

        service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        String stored = captor.getValue().getPassword();
        assertThat(stored).isNotEqualTo("password123");
        assertThat(stored).startsWith("$2");
        assertThat(passwordEncoder.matches("password123", stored)).isTrue();
    }

    @Test
    void createUser_usernameWithSpaces_savesTrimmedUsername() {
        stubCreateHappyPath();

        service.createUserForCompany(companyUuid, null, new CreateUserRequest("  ali  ", "password123", roleUuid));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("ali");
        verify(userRepository).existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali");
    }

    @Test
    void createUser_unknownCompany_throwsCompanyNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(UserCompanyNotFoundException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_usernameAlreadyExistsInCompany_throwsDuplicateUsername() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali")).thenReturn(true);

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(DuplicateUsernameException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_duplicateCheckIsScopedToRequestedCompany() {
        stubCreateHappyPath();

        service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid));

        verify(userRepository).existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali");
        verify(userRepository, never()).existsByCompany_UuidAndUsernameIgnoreCase(
                org.mockito.ArgumentMatchers.argThat(id -> !id.equals(companyUuid)), any());
    }

    @Test
    void createUser_unknownRole_throwsRoleNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(UserRoleNotFoundException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_roleBelongsToAnotherCompany_throwsInvalidUserRole() {
        role.setCompany(otherCompany());
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(InvalidUserRoleException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_roleWithoutCompany_throwsInvalidUserRole() {
        role.setCompany(null);
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(InvalidUserRoleException.class);
    }

    @Test
    void createUser_creatorFromSameCompany_setsCreatedBy() {
        stubCreateHappyPath();
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.of(existingUser(creatorUuid, company, "boss")));

        UserResponse response = service.createUserForCompany(companyUuid, creatorUuid, new CreateUserRequest("ali", "password123", roleUuid));

        assertThat(response.createdByUuid()).isEqualTo(creatorUuid);
    }

    @Test
    void createUser_creatorFromAnotherCompany_throwsInvalidCreator() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.of(existingUser(creatorUuid, otherCompany(), "boss")));

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, creatorUuid, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(InvalidCreatorException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_unknownCreator_throwsUserNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, creatorUuid, new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void createUser_usesCompanyAndCreatorFromAuthenticatedUser() {
        stubCreateHappyPath();
        UUID currentUserUuid = UUID.randomUUID();
        authenticatedInCompany();
        when(currentUserService.getCurrentUserUuid()).thenReturn(currentUserUuid);
        when(userRepository.findById(currentUserUuid))
                .thenReturn(Optional.of(existingUser(currentUserUuid, company, "boss")));

        UserResponse response = service.createUser(new CreateUserRequest("ali", "password123", roleUuid));

        assertThat(response.companyUuid()).isEqualTo(companyUuid);
        assertThat(response.createdByUuid()).isEqualTo(currentUserUuid);
    }

    @Test
    void createUser_authenticatedUserNotFound_throwsUserNotFound() {
        authenticatedInCompany();
        UUID currentUserUuid = UUID.randomUUID();
        when(currentUserService.getCurrentUserUuid()).thenReturn(currentUserUuid);
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.findById(currentUserUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest("ali", "password123", roleUuid)))
                .isInstanceOf(UserNotFoundException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserForCompany_doesNotReadAuthentication() {
        stubCreateHappyPath();

        service.createUserForCompany(companyUuid, null, new CreateUserRequest("owner", "password123", roleUuid));

        verifyNoInteractions(currentUserService);
    }

    // ---------- OWNER rolü ----------

    private Role ownerRole(String name) {
        Role owner = new Role();
        owner.setUuid(UUID.randomUUID());
        owner.setCompany(company);
        owner.setName(name);
        return owner;
    }

    @Test
    void createUser_ownerRole_throwsInvalidUserRoleAndDoesNotSave() {
        Role owner = ownerRole("OWNER");
        authenticatedInCompany();
        when(currentUserService.getCurrentUserUuid()).thenReturn(UUID.randomUUID());
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(owner.getUuid())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest("ali", "password123", owner.getUuid())))
                .isInstanceOf(InvalidUserRoleException.class)
                .hasMessage("OWNER rolü kullanıcıya atanamaz.");
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_ownerRoleInAnyLetterCase_isRejected() {
        Role owner = ownerRole("Owner");
        authenticatedInCompany();
        when(currentUserService.getCurrentUserUuid()).thenReturn(UUID.randomUUID());
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(owner.getUuid())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest("ali", "password123", owner.getUuid())))
                .isInstanceOf(InvalidUserRoleException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserForCompany_ownerRole_isAllowedForCompanyOnboarding() {
        Role owner = ownerRole("OWNER");
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(owner.getUuid())).thenReturn(Optional.of(owner));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.createUserForCompany(companyUuid, null,
                new CreateUserRequest("owner", "password123", owner.getUuid()));

        assertThat(response.roleName()).isEqualTo("OWNER");
    }

    @Test
    void updateUser_assigningOwnerRole_throwsInvalidUserRoleAndDoesNotSave() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        Role owner = ownerRole("OWNER");
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(roleRepository.findById(owner.getUuid())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, owner.getUuid())))
                .isInstanceOf(InvalidUserRoleException.class)
                .hasMessage("OWNER rolü kullanıcıya atanamaz.");
        verify(userRepository, never()).saveAndFlush(any());
    }

    private User ownerAccount(UUID uuid) {
        User user = existingUser(uuid, company, "owner");
        user.setRole(ownerRole("OWNER"));
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void updateUser_ownerAccount_isRejectedEvenWithoutRoleChange() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User owner = ownerAccount(uuid);
        String oldHash = owner.getPassword();

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("owner", "newPassword1", owner.getRole().getUuid())))
                .isInstanceOf(OwnerProtectedException.class);
        assertThat(owner.getPassword()).isEqualTo(oldHash);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteUser_ownerAccount_isRejected() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User owner = ownerAccount(uuid);

        assertThatThrownBy(() -> service.deleteUser(uuid)).isInstanceOf(OwnerProtectedException.class);
        assertThat(owner.getIsActive()).isTrue();
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserForCompany_secondOwner_isRejected() {
        Role owner = ownerRole("OWNER");
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(owner.getUuid())).thenReturn(Optional.of(owner));
        when(userRepository.existsByRole_Uuid(owner.getUuid())).thenReturn(true);

        assertThatThrownBy(() -> service.createUserForCompany(companyUuid, null,
                new CreateUserRequest("owner2", "password123", owner.getUuid())))
                .isInstanceOf(OwnerProtectedException.class);
        verify(userRepository, never()).save(any());
    }

    // ---------- getUser / getUsers ----------

    @Test
    void getUser_existingUuid_returnsMappedResponse() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));

        UserResponse response = service.getUser(uuid);

        assertThat(response.uuid()).isEqualTo(uuid);
        assertThat(response.username()).isEqualTo("ali");
        assertThat(response.isActive()).isTrue();
    }

    @Test
    void getUser_notInAuthenticatedCompany_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getUser(uuid)).isInstanceOf(UserNotFoundException.class);
        verify(userRepository, never()).findById(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getUsers_delegatesToRepositoryWithSpecificationAndPageable() {
        authenticatedInCompany();
        Pageable pageable = PageRequest.of(0, 5);
        Page<User> page = new PageImpl<>(List.of(existingUser(UUID.randomUUID(), company, "ali")));
        when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        Page<UserResponse> result = service.getUsers(true, pageable);

        assertThat(result.getContent()).extracting(UserResponse::username).containsExactly("ali");
        verify(userRepository).findAll(any(Specification.class), org.mockito.ArgumentMatchers.eq(pageable));
    }

    @Test
    void getUsers_sortByPassword_isRejectedBeforeQuerying() {
        Pageable pageable = PageRequest.of(0, 5, org.springframework.data.domain.Sort.by("password"));

        assertThatThrownBy(() -> service.getUsers(true, pageable))
                .isInstanceOf(com.maserapos.exception.InvalidSortPropertyException.class);
        verifyNoInteractions(userRepository);
    }

    // ---------- updateUser ----------

    @Test
    void updateUser_validRequest_updatesUsernameAndRole() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        Role newRole = new Role();
        newRole.setUuid(UUID.randomUUID());
        newRole.setCompany(company);
        newRole.setName("cashier");
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(newRole.getUuid())).thenReturn(Optional.of(newRole));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        UserResponse response = service.updateUser(uuid, new UpdateUserRequest("  veli ", null, newRole.getUuid()));

        assertThat(response.username()).isEqualTo("veli");
        assertThat(response.roleUuid()).isEqualTo(newRole.getUuid());
        assertThat(response.roleName()).isEqualTo("cashier");
    }

    @Test
    void updateUser_passwordNull_keepsExistingPasswordHash() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid));

        assertThat(existing.getPassword()).isEqualTo(oldHash);
    }

    @Test
    void updateUser_passwordBlank_keepsExistingPasswordHash() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", "        ", roleUuid));

        assertThat(existing.getPassword()).isEqualTo(oldHash);
    }

    @Test
    void updateUser_newPassword_storesNewBcryptHash() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", "brandNewPass1", roleUuid));

        assertThat(existing.getPassword()).isNotEqualTo(oldHash).isNotEqualTo("brandNewPass1");
        assertThat(passwordEncoder.matches("brandNewPass1", existing.getPassword())).isTrue();
    }

    @Test
    void updateUser_unknownUser_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void updateUser_usernameUsedByAnotherUserInSameCompany_throwsDuplicate() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyUuid, "veli", uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("veli", null, roleUuid)))
                .isInstanceOf(DuplicateUsernameException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateUser_roleFromAnotherCompany_throwsInvalidUserRole() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        role.setCompany(otherCompany());
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(InvalidUserRoleException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateUser_unknownRole_throwsRoleNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(UserRoleNotFoundException.class);
    }

    // ---------- deleteUser / activateUser ----------

    @Test
    void deleteUser_existingUser_softDeletesByDeactivating() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));

        service.deleteUser(uuid);

        assertThat(existing.getIsActive()).isFalse();
        verify(userRepository).save(existing);
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void deleteUser_unknownUser_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteUser(uuid)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void activateUser_inactiveUser_setsActive() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        existing.setIsActive(false);
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        UserResponse response = service.activateUser(uuid);

        assertThat(response.isActive()).isTrue();
    }

    @Test
    void activateUser_unknownUser_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(userRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.activateUser(uuid)).isInstanceOf(UserNotFoundException.class);
    }
}
