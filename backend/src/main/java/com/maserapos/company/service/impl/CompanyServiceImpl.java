package com.maserapos.company.service.impl;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.service.AuditLogService;
import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.entity.Company;
import com.maserapos.company.exception.CompanyAlreadyExistsException;
import com.maserapos.company.exception.CompanyNotFoundException;
import com.maserapos.company.mapper.CompanyMapper;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.company.service.CompanyService;
import com.maserapos.permission.service.PermissionService;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.entity.Role;
import com.maserapos.role.service.RoleService;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.service.UserService;
import com.maserapos.validation.EmailNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyServiceImpl implements CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanyMapper companyMapper;
    private final UserService userService;
    private final RoleService roleService;
    private final CurrentUserService currentUserService;
    private final PermissionService permissionService;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public CompanyResponse createCompany(CreateCompanyRequest request) {
        String email = EmailNormalizer.normalize(request.contactEmail());
        String phone = normalizePhone(request.phone());

        if (companyRepository.existsByContactEmail(email)) {
            throw emailConflict();
        }
        if (phone != null && companyRepository.existsByPhone(phone)) {
            throw phoneConflict();
        }
        Company company = companyMapper.toEntity(request);
        company.setCompanyName(request.companyName().trim());
        company.setContactEmail(email);
        company.setPhone(phone);
        Company savedCompany = companyRepository.save(company);
        createRootUser(savedCompany.getUuid(), request.password());
        return companyMapper.toResponse(savedCompany);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyResponse getCompany() {
        return companyMapper.toResponse(findCompany(currentUserService.getCurrentCompanyUuid()));
    }

    @Override
    @Transactional
    public CompanyResponse updateCompany(UpdateCompanyRequest request) {
        UUID uuid = currentUserService.getCurrentCompanyUuid();
        Company company = findCompany(uuid);
        String email = EmailNormalizer.normalize(request.contactEmail());
        String phone = normalizePhone(request.phone());

        // Bu e-posta sahibin giriş bilgisidir. Çakışma kontrolünden önce bakılır: yetkisiz kişi e-posta sorgulayamaz.
        if (!email.equals(company.getContactEmail())) {
            permissionService.requireActorIsOwner();
        }
        if (companyRepository.existsByContactEmailAndUuidNot(email, uuid)) {
            throw emailConflict();
        }
        if (phone != null && companyRepository.existsByPhoneAndUuidNot(phone, uuid)) {
            throw phoneConflict();
        }

        Set<String> changedFields = changedFields(company, request.companyName().trim(), email, phone);
        companyMapper.updateEntity(request, company);
        company.setCompanyName(request.companyName().trim());
        company.setContactEmail(email);
        company.setPhone(phone);
        Company savedCompany = companyRepository.saveAndFlush(company);
        if (!changedFields.isEmpty()) {
            auditLogService.record(AuditAction.COMPANY_UPDATED, AuditEntityType.COMPANY, uuid,
                    Map.of("changedFields", changedFields));
        }
        return companyMapper.toResponse(savedCompany);
    }

    @Override
    @Transactional
    public void deleteCompany() {
        Company company = findCompany(currentUserService.getCurrentCompanyUuid());
        recordIfActiveChanges(company, false, AuditAction.COMPANY_DEACTIVATED);
        company.setIsActive(false);
        companyRepository.save(company);
    }

    @Override
    @Transactional
    public CompanyResponse activateCompany() {
        Company company = findCompany(currentUserService.getCurrentCompanyUuid());
        recordIfActiveChanges(company, true, AuditAction.COMPANY_ACTIVATED);
        company.setIsActive(true);
        return companyMapper.toResponse(companyRepository.saveAndFlush(company));
    }

    // Audit'e e-posta/telefon değeri değil, yalnızca değişen alan adı yazılır.
    private Set<String> changedFields(Company company, String companyName, String email, String phone) {
        Set<String> changed = new TreeSet<>();
        if (!Objects.equals(company.getCompanyName(), companyName)) {
            changed.add("companyName");
        }
        if (!Objects.equals(company.getContactEmail(), email)) {
            changed.add("contactEmail");
        }
        if (!Objects.equals(company.getPhone(), phone)) {
            changed.add("phone");
        }
        return changed;
    }

    private void recordIfActiveChanges(Company company, boolean active, AuditAction action) {
        if (!Boolean.valueOf(active).equals(company.getIsActive())) {
            auditLogService.record(action, AuditEntityType.COMPANY, company.getUuid(), Map.of());
        }
    }

    private Company findCompany(UUID uuid) {
        return companyRepository.findById(uuid)
                .orElseThrow(CompanyNotFoundException::new);
    }

    private String normalizePhone(String phone) {
        return (phone == null || phone.isBlank()) ? null : phone.trim();
    }

    private CompanyAlreadyExistsException emailConflict() {
        return new CompanyAlreadyExistsException("Bu email ile kayıtlı bir şirket zaten var.");
    }

    private CompanyAlreadyExistsException phoneConflict() {
        return new CompanyAlreadyExistsException("Bu telefon ile kayıtlı bir şirket zaten var.");
    }

    private void createRootUser(UUID companyUuid, String password) {
        RoleResponse roleResponse = roleService.createRoleForCompany(
                companyUuid,
                new CreateRoleRequest(Role.OWNER_NAME)
        );
        permissionService.grantAllToRole(companyUuid, roleResponse.uuid());
        userService.createUserForCompany(
                companyUuid,
                null,
                new CreateUserRequest(
                        "owner",
                        password,
                        roleResponse.uuid()
                )
        );

    }
}
