package com.maserapos.company.mapper;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.entity.Company;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface CompanyMapper {
    Company toEntity(CreateCompanyRequest createCompanyRequest);

    CompanyResponse toResponse(Company company);

    void updateEntity(UpdateCompanyRequest updateCompanyRequest, @MappingTarget Company company);
}
