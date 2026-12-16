package com.maserapos.company.repository;

import com.maserapos.company.entity.Company;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
    boolean existsByContactEmailIgnoreCase(String contactEmail);

    boolean existsByContactEmailIgnoreCaseAndUuidNot(String contactEmail, UUID uuid);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndUuidNot(String phone, UUID uuid);

    Page<Company> findAllByIsActive(Boolean isActive, Pageable pageable);
}
