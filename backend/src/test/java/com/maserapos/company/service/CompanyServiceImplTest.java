package com.maserapos.company.service;

import com.maserapos.audit.service.AuditLogService;
import com.maserapos.permission.service.PermissionService;
import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.entity.Company;
import com.maserapos.company.exception.CompanyAlreadyExistsException;
import com.maserapos.company.exception.CompanyNotFoundException;
import com.maserapos.company.mapper.CompanyMapper;
import com.maserapos.company.mapper.CompanyMapperImpl;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.company.service.impl.CompanyServiceImpl;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.service.RoleService;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserService userService;
    @Mock
    private RoleService roleService;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private AuditLogService auditLogService;

    // Mapper gerçek (MapStruct) implementasyonu ile kullanılır; mock'lanmaz.
    private final CompanyMapper companyMapper = new CompanyMapperImpl();

    private CompanyServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompanyServiceImpl(companyRepository, companyMapper, userService, roleService, currentUserService, permissionService, auditLogService);
    }

    private Company persistedCompany(UUID uuid) {
        Company company = new Company();
        company.setUuid(uuid);
        company.setCompanyName("Masera Cafe");
        company.setContactEmail("info@masera.com");
        company.setPhone("+905551234567");
        company.setIsActive(true);
        return company;
    }

    private void stubSaveAssigningUuid(UUID uuid) {
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> {
            Company c = inv.getArgument(0);
            c.setUuid(uuid);
            return c;
        });
    }

    private void stubRootCreation(UUID roleUuid) {
        when(roleService.createRoleForCompany(any(UUID.class), any(CreateRoleRequest.class)))
                .thenReturn(new RoleResponse(roleUuid, null, "OWNER"));
    }

    // ---------- createCompany ----------

    @Test
    void createCompany_validRequest_returnsResponseWithSavedValues() {
        UUID companyUuid = UUID.randomUUID();
        stubSaveAssigningUuid(companyUuid);
        stubRootCreation(UUID.randomUUID());
        var request = new CreateCompanyRequest("Masera Cafe", "info@masera.com", "password123", "+905551234567");

        CompanyResponse response = service.createCompany(request);

        assertThat(response.uuid()).isEqualTo(companyUuid);
        assertThat(response.companyName()).isEqualTo("Masera Cafe");
        assertThat(response.contactEmail()).isEqualTo("info@masera.com");
        assertThat(response.phone()).isEqualTo("+905551234567");
    }

    @Test
    void createCompany_emailWithUppercaseAndSpaces_savesTrimmedLowercaseEmail() {
        stubSaveAssigningUuid(UUID.randomUUID());
        stubRootCreation(UUID.randomUUID());
        var request = new CreateCompanyRequest("Masera", "  INFO@Masera.COM ", "password123", null);

        service.createCompany(request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).save(captor.capture());
        assertThat(captor.getValue().getContactEmail()).isEqualTo("info@masera.com");
        verify(companyRepository).existsByContactEmail("info@masera.com");
    }

    @Test
    void createCompany_nameWithSurroundingSpaces_savesTrimmedName() {
        stubSaveAssigningUuid(UUID.randomUUID());
        stubRootCreation(UUID.randomUUID());
        var request = new CreateCompanyRequest("  Masera Cafe  ", "a@b.com", "password123", null);

        service.createCompany(request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).save(captor.capture());
        assertThat(captor.getValue().getCompanyName()).isEqualTo("Masera Cafe");
    }

    @Test
    void createCompany_blankPhone_savesNullPhoneAndSkipsPhoneUniquenessCheck() {
        stubSaveAssigningUuid(UUID.randomUUID());
        stubRootCreation(UUID.randomUUID());
        var request = new CreateCompanyRequest("Masera", "a@b.com", "password123", "   ");

        service.createCompany(request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).save(captor.capture());
        assertThat(captor.getValue().getPhone()).isNull();
        verify(companyRepository, never()).existsByPhone(anyString());
    }

    @Test
    void createCompany_phoneProvided_checksPhoneUniquenessWithTrimmedValue() {
        stubSaveAssigningUuid(UUID.randomUUID());
        stubRootCreation(UUID.randomUUID());
        var request = new CreateCompanyRequest("Masera", "a@b.com", "password123", " 05551234567 ");

        service.createCompany(request);

        verify(companyRepository).existsByPhone("05551234567");
    }

    @Test
    void createCompany_duplicateEmail_throwsConflictAndSavesNothing() {
        when(companyRepository.existsByContactEmail("info@masera.com")).thenReturn(true);
        var request = new CreateCompanyRequest("Masera", "INFO@masera.com", "password123", null);

        assertThatThrownBy(() -> service.createCompany(request))
                .isInstanceOf(CompanyAlreadyExistsException.class)
                .hasMessageContaining("email");

        verify(companyRepository, never()).save(any());
        verifyNoInteractions(roleService, userService);
    }

    @Test
    void createCompany_duplicatePhone_throwsConflictAndSavesNothing() {
        when(companyRepository.existsByPhone("+905551234567")).thenReturn(true);
        var request = new CreateCompanyRequest("Masera", "a@b.com", "password123", "+905551234567");

        assertThatThrownBy(() -> service.createCompany(request))
                .isInstanceOf(CompanyAlreadyExistsException.class)
                .hasMessageContaining("telefon");

        verify(companyRepository, never()).save(any());
        verifyNoInteractions(roleService, userService);
    }

    @Test
    void createCompany_validRequest_createsOwnerRoleThenOwnerUserForNewCompany() {
        UUID companyUuid = UUID.randomUUID();
        UUID ownerRoleUuid = UUID.randomUUID();
        stubSaveAssigningUuid(companyUuid);
        stubRootCreation(ownerRoleUuid);
        var request = new CreateCompanyRequest("Masera", "a@b.com", "s3cretPass", null);

        service.createCompany(request);

        InOrder order = inOrder(companyRepository, roleService, userService);
        ArgumentCaptor<CreateRoleRequest> roleCaptor = ArgumentCaptor.forClass(CreateRoleRequest.class);
        ArgumentCaptor<CreateUserRequest> userCaptor = ArgumentCaptor.forClass(CreateUserRequest.class);
        order.verify(companyRepository).save(any(Company.class));
        order.verify(roleService).createRoleForCompany(eq(companyUuid), roleCaptor.capture());
        order.verify(userService).createUserForCompany(eq(companyUuid), isNull(), userCaptor.capture());

        assertThat(roleCaptor.getValue().name()).isEqualTo("OWNER");
        CreateUserRequest user = userCaptor.getValue();
        assertThat(user.username()).isEqualTo("owner");
        assertThat(user.password()).isEqualTo("s3cretPass");
        assertThat(user.roleUuid()).isEqualTo(ownerRoleUuid);
    }

    @Test
    void createCompany_ownerRoleCreationFails_propagatesExceptionAndDoesNotCreateUser() {
        stubSaveAssigningUuid(UUID.randomUUID());
        when(roleService.createRoleForCompany(any(), any())).thenThrow(new IllegalStateException("boom"));
        var request = new CreateCompanyRequest("Masera", "a@b.com", "password123", null);

        assertThatThrownBy(() -> service.createCompany(request))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(userService);
    }

    // ---------- getCompany ----------

    @Test
    void getCompany_existingUuid_returnsMappedResponse() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(persistedCompany(uuid)));

        CompanyResponse response = service.getCompany();

        assertThat(response.uuid()).isEqualTo(uuid);
        assertThat(response.companyName()).isEqualTo("Masera Cafe");
        assertThat(response.isActive()).isTrue();
    }

    @Test
    void getCompany_unknownUuid_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCompany()).isInstanceOf(CompanyNotFoundException.class);
    }

    // ---------- updateCompany ----------

    @Test
    void updateCompany_validRequest_updatesAndNormalizesFields() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        Company existing = persistedCompany(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(companyRepository.saveAndFlush(existing)).thenReturn(existing);
        var request = new UpdateCompanyRequest("  New Name ", " NEW@Mail.com ", " 05550000000 ");

        CompanyResponse response = service.updateCompany(request);

        assertThat(response.companyName()).isEqualTo("New Name");
        assertThat(response.contactEmail()).isEqualTo("new@mail.com");
        assertThat(response.phone()).isEqualTo("05550000000");
        assertThat(response.isActive()).isTrue();
    }

    @Test
    void updateCompany_nullPhone_clearsPhoneAndSkipsPhoneCheck() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        Company existing = persistedCompany(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(companyRepository.saveAndFlush(existing)).thenReturn(existing);

        CompanyResponse response = service.updateCompany(new UpdateCompanyRequest("Masera", "a@b.com", null));

        assertThat(response.phone()).isNull();
        verify(companyRepository, never()).existsByPhoneAndUuidNot(anyString(), any());
    }

    @Test
    void updateCompany_unknownUuid_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateCompany(new UpdateCompanyRequest("Masera", "a@b.com", null)))
                .isInstanceOf(CompanyNotFoundException.class);
        verify(companyRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateCompany_emailUsedByAnotherCompany_throwsConflict() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(persistedCompany(uuid)));
        when(companyRepository.existsByContactEmailAndUuidNot("taken@mail.com", uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.updateCompany(new UpdateCompanyRequest("Masera", "Taken@mail.com", null)))
                .isInstanceOf(CompanyAlreadyExistsException.class);
        verify(companyRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateCompany_phoneUsedByAnotherCompany_throwsConflict() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(persistedCompany(uuid)));
        when(companyRepository.existsByPhoneAndUuidNot("05559999999", uuid)).thenReturn(true);

        assertThatThrownBy(() -> service.updateCompany(new UpdateCompanyRequest("Masera", "a@b.com", "05559999999")))
                .isInstanceOf(CompanyAlreadyExistsException.class);
        verify(companyRepository, never()).saveAndFlush(any());
    }

    // ---------- deleteCompany / activateCompany ----------

    @Test
    void deleteCompany_existingUuid_softDeletesByDeactivating() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        Company existing = persistedCompany(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(existing));

        service.deleteCompany();

        assertThat(existing.getIsActive()).isFalse();
        verify(companyRepository).save(existing);
        verify(companyRepository, never()).delete(any());
        verify(companyRepository, never()).deleteById(any());
    }

    @Test
    void deleteCompany_unknownUuid_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteCompany()).isInstanceOf(CompanyNotFoundException.class);
    }

    @Test
    void activateCompany_inactiveCompany_setsActiveAndReturnsResponse() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        Company existing = persistedCompany(uuid);
        existing.setIsActive(false);
        when(companyRepository.findById(uuid)).thenReturn(Optional.of(existing));
        when(companyRepository.saveAndFlush(existing)).thenReturn(existing);

        CompanyResponse response = service.activateCompany();

        assertThat(response.isActive()).isTrue();
    }

    @Test
    void activateCompany_unknownUuid_throwsNotFound() {
        UUID uuid = UUID.randomUUID();
        when(currentUserService.getCurrentCompanyUuid()).thenReturn(uuid);
        when(companyRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.activateCompany()).isInstanceOf(CompanyNotFoundException.class);
    }
}
