package com.maserapos.audit.dto;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID uuid,
        UUID actorUserUuid,
        AuditAction action,
        AuditEntityType entityType,
        UUID entityUuid,
        String details,
        String ipAddress,
        Instant createdAt
) {
}
