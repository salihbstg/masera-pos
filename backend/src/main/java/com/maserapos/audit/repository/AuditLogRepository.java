package com.maserapos.audit.repository;

import com.maserapos.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/** Bilerek JpaRepository değildir: silme/güncelleme metotları sunulmaz. */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    AuditLog save(AuditLog auditLog);

    Page<AuditLog> findAllByCompanyUuid(UUID companyUuid, Pageable pageable);
}
