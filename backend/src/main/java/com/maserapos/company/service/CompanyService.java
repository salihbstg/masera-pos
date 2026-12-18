package com.maserapos.company.service;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;

public interface CompanyService {
    CompanyResponse createCompany(CreateCompanyRequest createCompanyRequest);

    CompanyResponse getCompany();

    CompanyResponse updateCompany(UpdateCompanyRequest updateCompanyRequest);

    void deleteCompany();

    CompanyResponse activateCompany();
}
