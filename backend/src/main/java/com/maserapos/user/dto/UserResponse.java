package com.maserapos.user.dto;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID uuid,
        UUID companyUuid,
        String username,
        UUID roleUuid,
        String roleName,
        UUID createdByUuid,
        Boolean isActive,
        Instant createdAt,
        Instant updatedAt
) {
}
