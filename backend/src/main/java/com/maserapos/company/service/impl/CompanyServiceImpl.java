package com.maserapos.company.service.impl;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.entity.Company;
import com.maserapos.company.mapper.CompanyMapper;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.company.service.CompanyService;
import com.maserapos.role.dto.CreateRoleRequest;
import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.entity.Role;
import com.maserapos.role.service.RoleService;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.service.UserService;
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
public class CompanyServiceImpl implements CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanyMapper companyMapper;
    private final UserService userService;
    private final RoleService roleService;

    @Override
    @Transactional
    public CompanyResponse createCompany(CreateCompanyRequest request) {
        String email = normalizeEmail(request.contactEmail());
        String phone = normalizePhone(request.phone());

        if (companyRepository.existsByContactEmailIgnoreCase(email)) {
            throw emailConflict();
        }
        if (phone != null && companyRepository.existsByPhone(phone)) {
            throw phoneConflict();
        }
        Company company = companyMapper.toEntity(request);
        company.setCompanyName(request.companyName().trim());
        company.setContactEmail(email);
        company.setPhone(phone);
        Company savedCompany=companyRepository.save(company);
        createRootUser(savedCompany.getUuid(),request.password());
        return companyMapper.toResponse(savedCompany);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyResponse getCompany(UUID uuid) {
        return companyMapper.toResponse(findCompany(uuid));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompanyResponse> getCompanies(Boolean isActive, Pageable pageable) {
        Page<Company> page = isActive == null
                ? companyRepository.findAll(pageable)
                : companyRepository.findAllByIsActive(isActive, pageable);
        return page.map(companyMapper::toResponse);
    }

    @Override
    @Transactional
    public CompanyResponse updateCompany(UUID uuid, UpdateCompanyRequest request) {
        Company company = findCompany(uuid);
        String email = normalizeEmail(request.contactEmail());
        String phone = normalizePhone(request.phone());

        if (companyRepository.existsByContactEmailIgnoreCaseAndUuidNot(email, uuid)) {
            throw emailConflict();
        }
        if (phone != null && companyRepository.existsByPhoneAndUuidNot(phone, uuid)) {
            throw phoneConflict();
        }

        companyMapper.updateEntity(request, company);
        company.setCompanyName(request.companyName().trim());
        company.setContactEmail(email);
        company.setPhone(phone);
        return companyMapper.toResponse(companyRepository.saveAndFlush(company));
    }

    @Override
    @Transactional
    public void deleteCompany(UUID uuid) {
        Company company = findCompany(uuid);
        company.setIsActive(false);
        companyRepository.save(company);
    }

    @Override
    @Transactional
    public CompanyResponse activateCompany(UUID uuid) {
        Company company = findCompany(uuid);
        company.setIsActive(true);
        return companyMapper.toResponse(companyRepository.saveAndFlush(company));
    }

    private Company findCompany(UUID uuid) {
        return companyRepository.findById(uuid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Şirket bulunamadı."));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private String normalizePhone(String phone) {
        return (phone == null || phone.isBlank()) ? null : phone.trim();
    }

    private ResponseStatusException emailConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Bu email ile kayıtlı bir şirket zaten var.");
    }

    private ResponseStatusException phoneConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Bu telefon ile kayıtlı bir şirket zaten var.");
    }
    private void createRootUser(UUID companyUuid,String password){
        RoleResponse roleResponse = roleService.createRole(
                new CreateRoleRequest(
                        companyUuid,
                        "owner")
        );
        userService.createUser(
                new CreateUserRequest(
                        companyUuid,
                        "owner",
                        password,
                        roleResponse.uuid(),
                        null
                )
        );

    }
}
