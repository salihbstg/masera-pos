package com.maserapos.company.repository;

import com.maserapos.company.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** contactEmail normalize edilmiş saklanır: parametreler EmailNormalizer'dan geçmiş olmalıdır. */
public interface CompanyRepository extends JpaRepository<Company, UUID> {
    boolean existsByContactEmail(String contactEmail);

    boolean existsByContactEmailAndUuidNot(String contactEmail, UUID uuid);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndUuidNot(String phone, UUID uuid);

    Optional<Company> findByContactEmail(String contactEmail);

    Optional<Company> findByPortalAddress(UUID portalAddress);
}
