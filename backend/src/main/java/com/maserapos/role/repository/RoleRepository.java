package com.maserapos.role.repository;

import com.maserapos.role.entity.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    boolean existsByCompany_UuidAndNameIgnoreCase(UUID companyUuid, String name);

    boolean existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(UUID companyUuid, String name, UUID uuid);

    Page<Role> findAllByCompany_Uuid(UUID companyUuid, Pageable pageable);
}
