package com.maserapos.company.controller;

import com.maserapos.company.dto.CompanyResponse;
import com.maserapos.company.dto.CreateCompanyRequest;
import com.maserapos.company.dto.UpdateCompanyRequest;
import com.maserapos.company.service.CompanyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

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

    @GetMapping("/{uuid}")
    public ResponseEntity<CompanyResponse> getCompany(@PathVariable UUID uuid) {
        return ResponseEntity.ok(companyService.getCompany(uuid));
    }

    @GetMapping
    public ResponseEntity<Page<CompanyResponse>> getCompanies(
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(size = 20, sort = "companyName") Pageable pageable) {
        return ResponseEntity.ok(companyService.getCompanies(isActive, pageable));
    }

    @PutMapping("/{uuid}")
    public ResponseEntity<CompanyResponse> updateCompany(
            @PathVariable UUID uuid,
            @RequestBody @Valid UpdateCompanyRequest updateCompanyRequest) {
        return ResponseEntity.ok(companyService.updateCompany(uuid, updateCompanyRequest));
    }

    @PatchMapping("/{uuid}/activate")
    public ResponseEntity<CompanyResponse> activateCompany(@PathVariable UUID uuid) {
        return ResponseEntity.ok(companyService.activateCompany(uuid));
    }

    @DeleteMapping("/{uuid}")
    public ResponseEntity<Void> deleteCompany(@PathVariable UUID uuid) {
        companyService.deleteCompany(uuid);
        return ResponseEntity.noContent().build();
    }

}
