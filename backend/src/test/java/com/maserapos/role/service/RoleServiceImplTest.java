package com.maserapos.role.service;

import com.maserapos.audit.service.AuditLogService;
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
import com.maserapos.role.mapper.RoleMapperImpl;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.role.service.impl.RoleServiceImpl;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.user.repository.UserRepository;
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
class RoleServiceImplTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private AuditLogService auditLogService;

    private final RoleMapper roleMapper = new RoleMapperImpl();

    private RoleServiceImpl service;

    private final UUID companyUuid = UUID.randomUUID();
    private Company company;

    @BeforeEach
    void setUp() {
        service = new RoleServiceImpl(roleRepository, companyRepository, userRepository, roleMapper, currentUserService, auditLogService);
        company = new Company();
        company.setUuid(companyUuid);
    }

    // Kimliği doğrulanmış kullanıcının şirketi (JWT companyId claim'i) = companyUuid.
    private void authenticatedInCompany() {
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(companyUuid);
    }

    private Role role(UUID uuid, String name) {
        Role role = new Role();
        role.setUuid(uuid);
        role.setCompany(company);
        role.setName(name);
        return role;
    }

    // ---------- createRole ----------

    @Test
    void createRole_validRequest_savesTrimmedNameWithJwtCompanyAndReturnsResponse() {
        authenticatedInCompany();
        UUID roleUuid = UUID.randomUUID();
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> {
            Role r = inv.getArgument(0);
            r.setUuid(roleUuid);
            return r;
        });

        RoleResponse response = service.createRole(new CreateRoleRequest("  waiter "));

        ArgumentCaptor<Role> captor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("waiter");
        assertThat(captor.getValue().getCompany()).isSameAs(company);
        assertThat(response).isEqualTo(new RoleResponse(roleUuid, companyUuid, "waiter"));
    }

    @Test
    void createRole_unknownCompany_throwsCompanyNotFound() {
        authenticatedInCompany();
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest("waiter")))
                .isInstanceOf(RoleCompanyNotFoundException.class);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void createRole_nameAlreadyExistsInCompany_throwsDuplicate() {
        authenticatedInCompany();
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.existsByCompany_UuidAndNameIgnoreCase(companyUuid, "waiter")).thenReturn(true);

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest(" waiter ")))
                .isInstanceOf(DuplicateRoleNameException.class);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void createRoleForCompany_usesGivenCompanyAndDoesNotReadAuthentication() {
        when(companyRepository.findById(companyUuid)).thenReturn(Optional.of(company));
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        RoleResponse response = service.createRoleForCompany(companyUuid, new CreateRoleRequest("OWNER"));

        assertThat(response.companyUuid()).isEqualTo(companyUuid);
        assertThat(response.name()).isEqualTo("OWNER");
        verifyNoInteractions(currentUserService);
    }

    // ---------- getRole / getRoles ----------

    @Test
    void getRole_existingUuid_returnsMappedResponse() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(role(uuid, "cashier")));

        assertThat(service.getRole(uuid)).isEqualTo(new RoleResponse(uuid, companyUuid, "cashier"));
    }

    @Test
    void getRole_notInAuthenticatedCompany_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRole(uuid)).isInstanceOf(RoleNotFoundException.class);
        verify(roleRepository, never()).findById(any());
    }

    @Test
    void getRoles_listsOnlyRolesOfAuthenticatedCompany() {
        authenticatedInCompany();
        Pageable pageable = PageRequest.of(0, 10);
        Page<Role> page = new PageImpl<>(List.of(role(UUID.randomUUID(), "a1")));
        when(roleRepository.findAllByCompany_Uuid(companyUuid, pageable)).thenReturn(page);

        assertThat(service.getRoles(pageable).getContent()).hasSize(1);
        verify(roleRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    void getRoles_sortByDisallowedProperty_isRejectedBeforeQuerying() {
        Pageable pageable = PageRequest.of(0, 10, org.springframework.data.domain.Sort.by("uuid"));

        assertThatThrownBy(() -> service.getRoles(pageable))
                .isInstanceOf(com.maserapos.exception.InvalidSortPropertyException.class);
        verifyNoInteractions(roleRepository);
    }

    // ---------- updateRole ----------

    @Test
    void updateRole_validRequest_renamesWithTrimmedName() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        Role existing = role(uuid, "old");
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(roleRepository.saveAndFlush(existing)).thenReturn(existing);

        RoleResponse response = service.updateRole(uuid, new UpdateRoleRequest("  new name "));

        assertThat(response.name()).isEqualTo("new name");
        assertThat(response.companyUuid()).isEqualTo(companyUuid);
    }

    @Test
    void updateRole_notInAuthenticatedCompany_throwsNotFound() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateRole(uuid, new UpdateRoleRequest("x1")))
                .isInstanceOf(RoleNotFoundException.class);
        verify(roleRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateRole_nameUsedByAnotherRoleInSameCompany_throwsDuplicate() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(role(uuid, "old")));
        when(roleRepository.existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(companyUuid, "taken", uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.updateRole(uuid, new UpdateRoleRequest("taken")))
                .isInstanceOf(DuplicateRoleNameException.class);
        verify(roleRepository, never()).saveAndFlush(any());
    }

    // ---------- deleteRole ----------

    @Test
    void deleteRole_unusedRole_deletesIt() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        Role existing = role(uuid, "temp");
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(existing));
        when(userRepository.existsByRole_Uuid(uuid)).thenReturn(false);

        service.deleteRole(uuid);

        verify(roleRepository).delete(existing);
    }

    @Test
    void deleteRole_roleAssignedToUsers_throwsInUseAndDoesNotDelete() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.of(role(uuid, "busy")));
        when(userRepository.existsByRole_Uuid(uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteRole(uuid)).isInstanceOf(RoleInUseException.class);
        verify(roleRepository, never()).delete(any());
    }

    @Test
    void deleteRole_notInAuthenticatedCompany_throwsNotFoundAndDeletesNothing() {
        authenticatedInCompany();
        UUID uuid = UUID.randomUUID();
        when(roleRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteRole(uuid)).isInstanceOf(RoleNotFoundException.class);
        verify(roleRepository, never()).delete(any());
    }
}
