package com.maserapos.user.service;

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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private RoleRepository roleRepository;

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
        service = new UserServiceImpl(userRepository, companyRepository, roleRepository, userMapper, passwordEncoder);
        company = new Company();
        company.setUuid(companyUuid);
        role = new Role();
        role.setUuid(roleUuid);
        role.setCompany(company);
        role.setName("waiter");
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

        UserResponse response = service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null));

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

        service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null));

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

        service.createUser(new CreateUserRequest(companyUuid, "  ali  ", "password123", roleUuid, null));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("ali");
        verify(userRepository).existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali");
    }

    @Test
    void createUser_unknownCompany_throwsCompanyNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null)))
                .isInstanceOf(UserCompanyNotFoundException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_usernameAlreadyExistsInCompany_throwsDuplicateUsername() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali")).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null)))
                .isInstanceOf(DuplicateUsernameException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_duplicateCheckIsScopedToRequestedCompany() {
        stubCreateHappyPath();

        service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null));

        verify(userRepository).existsByCompany_UuidAndUsernameIgnoreCase(companyUuid, "ali");
        verify(userRepository, never()).existsByCompany_UuidAndUsernameIgnoreCase(
                org.mockito.ArgumentMatchers.argThat(id -> !id.equals(companyUuid)), any());
    }

    @Test
    void createUser_unknownRole_throwsRoleNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null)))
                .isInstanceOf(UserRoleNotFoundException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_roleBelongsToAnotherCompany_throwsInvalidUserRole() {
        role.setCompany(otherCompany());
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null)))
                .isInstanceOf(InvalidUserRoleException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_roleWithoutCompany_throwsInvalidUserRole() {
        role.setCompany(null);
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, null)))
                .isInstanceOf(InvalidUserRoleException.class);
    }

    @Test
    void createUser_creatorFromSameCompany_setsCreatedBy() {
        stubCreateHappyPath();
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.of(existingUser(creatorUuid, company, "boss")));

        UserResponse response = service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, creatorUuid));

        assertThat(response.createdByUuid()).isEqualTo(creatorUuid);
    }

    @Test
    void createUser_creatorFromAnotherCompany_throwsInvalidCreator() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.of(existingUser(creatorUuid, otherCompany(), "boss")));

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, creatorUuid)))
                .isInstanceOf(InvalidCreatorException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_unknownCreator_throwsUserNotFound() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        UUID creatorUuid = UUID.randomUUID();
        when(userRepository.findById(creatorUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUser(new CreateUserRequest(companyUuid, "ali", "password123", roleUuid, creatorUuid)))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- getUser / getUsers ----------

    @Test
    void getUser_existingUuid_returnsMappedResponse() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));

        UserResponse response = service.getUser(uuid);

        assertThat(response.uuid()).isEqualTo(uuid);
        assertThat(response.username()).isEqualTo("ali");
        assertThat(response.isActive()).isTrue();
    }

    @Test
    void getUser_unknownUuid_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getUser(uuid)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getUsers_delegatesToRepositoryWithSpecificationAndPageable() {
        Pageable pageable = PageRequest.of(0, 5);
        Page<User> page = new PageImpl<>(List.of(existingUser(UUID.randomUUID(), company, "ali")));
        when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        Page<UserResponse> result = service.getUsers(companyUuid, true, pageable);

        assertThat(result.getContent()).extracting(UserResponse::username).containsExactly("ali");
        verify(userRepository).findAll(any(Specification.class), org.mockito.ArgumentMatchers.eq(pageable));
    }

    // ---------- updateUser ----------

    @Test
    void updateUser_validRequest_updatesUsernameAndRole() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        Role newRole = new Role();
        newRole.setUuid(UUID.randomUUID());
        newRole.setCompany(company);
        newRole.setName("cashier");
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(newRole.getUuid())).thenReturn(Optional.of(newRole));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        UserResponse response = service.updateUser(uuid, new UpdateUserRequest("  veli ", null, newRole.getUuid()));

        assertThat(response.username()).isEqualTo("veli");
        assertThat(response.roleUuid()).isEqualTo(newRole.getUuid());
        assertThat(response.roleName()).isEqualTo("cashier");
    }

    @Test
    void updateUser_passwordNull_keepsExistingPasswordHash() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid));

        assertThat(existing.getPassword()).isEqualTo(oldHash);
    }

    @Test
    void updateUser_passwordBlank_keepsExistingPasswordHash() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", "        ", roleUuid));

        assertThat(existing.getPassword()).isEqualTo(oldHash);
    }

    @Test
    void updateUser_newPassword_storesNewBcryptHash() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        String oldHash = existing.getPassword();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateUser(uuid, new UpdateUserRequest("ali", "brandNewPass1", roleUuid));

        assertThat(existing.getPassword()).isNotEqualTo(oldHash).isNotEqualTo("brandNewPass1");
        assertThat(passwordEncoder.matches("brandNewPass1", existing.getPassword())).isTrue();
    }

    @Test
    void updateUser_unknownUser_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void updateUser_usernameUsedByAnotherUserInSameCompany_throwsDuplicate() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyUuid, "veli", uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("veli", null, roleUuid)))
                .isInstanceOf(DuplicateUsernameException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateUser_roleFromAnotherCompany_throwsInvalidUserRole() {
        UUID uuid = UUID.randomUUID();
        role.setCompany(otherCompany());
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(InvalidUserRoleException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateUser_unknownRole_throwsRoleNotFound() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existingUser(uuid, company, "ali")));
        when(roleRepository.findById(roleUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUser(uuid, new UpdateUserRequest("ali", null, roleUuid)))
                .isInstanceOf(UserRoleNotFoundException.class);
    }

    // ---------- deleteUser / activateUser ----------

    @Test
    void deleteUser_existingUser_softDeletesByDeactivating() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));

        service.deleteUser(uuid);

        assertThat(existing.getIsActive()).isFalse();
        verify(userRepository).save(existing);
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void deleteUser_unknownUser_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteUser(uuid)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void activateUser_inactiveUser_setsActive() {
        UUID uuid = UUID.randomUUID();
        User existing = existingUser(uuid, company, "ali");
        existing.setIsActive(false);
        when(userRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        UserResponse response = service.activateUser(uuid);

        assertThat(response.isActive()).isTrue();
    }

    @Test
    void activateUser_unknownUser_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(userRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.activateUser(uuid)).isInstanceOf(UserNotFoundException.class);
    }
}
