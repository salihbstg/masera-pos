package com.maserapos.user.repository;

import com.maserapos.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    boolean existsByCompany_UuidAndUsernameIgnoreCase(UUID companyUuid, String username);

    boolean existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(UUID companyUuid, String username, UUID uuid);

    boolean existsByRole_Uuid(UUID roleUuid);
}
