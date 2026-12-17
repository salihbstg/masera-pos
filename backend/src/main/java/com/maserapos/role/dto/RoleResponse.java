package com.maserapos.role.dto;

import java.util.UUID;

public record RoleResponse(
        UUID uuid,
        UUID companyUuid,
        String name
) {
}
