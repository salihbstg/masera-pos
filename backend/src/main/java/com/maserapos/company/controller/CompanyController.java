package com.maserapos.company.controller;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/companies")
@RequiredArgsConstructor
public class CompanyController {
    private final CompanyService companyService;

    @PostMapping
    public ResponseEntity<CompanyResponse> createCompany(@RequestBody @Valid CreateCompanyRequest createCompanyRequest) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(companyService.createCompany(createCompanyRequest));
    }

    @GetMapping("/me")
    @PreAuthorize("@authz.has('COMPANY_READ')")
    public ResponseEntity<CompanyResponse> getCompany() {
        return ResponseEntity.ok(companyService.getCompany());
    }

    @PutMapping
    @PreAuthorize("@authz.has('COMPANY_UPDATE')")
    public ResponseEntity<CompanyResponse> updateCompany(
            @RequestBody @Valid UpdateCompanyRequest updateCompanyRequest) {
        return ResponseEntity.ok(companyService.updateCompany(updateCompanyRequest));
    }

    @PatchMapping("/activate")
    @PreAuthorize("@authz.has('COMPANY_ACTIVATE')")
    public ResponseEntity<CompanyResponse> activateCompany() {
        return ResponseEntity.ok(companyService.activateCompany());
    }

    @DeleteMapping
    @PreAuthorize("@authz.has('COMPANY_DEACTIVATE')")
    public ResponseEntity<Void> deleteCompany() {
        companyService.deleteCompany();
        return ResponseEntity.noContent().build();
    }

}
