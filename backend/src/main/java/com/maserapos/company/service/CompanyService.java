package com.maserapos.company.service;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CompanyService {
    CompanyResponse createCompany(CreateCompanyRequest createCompanyRequest);

    CompanyResponse getCompany(UUID uuid);

    Page<CompanyResponse> getCompanies(Boolean isActive, Pageable pageable);

    CompanyResponse updateCompany(UUID uuid, UpdateCompanyRequest updateCompanyRequest);

    void deleteCompany(UUID uuid);

    CompanyResponse activateCompany(UUID uuid);
}
