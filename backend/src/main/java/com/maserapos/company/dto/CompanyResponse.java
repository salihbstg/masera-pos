package com.maserapos.company.dto;

import java.time.Instant;
import java.util.UUID;

public record CompanyResponse(
        UUID uuid,
        String companyName,
        String contactEmail,
        String phone,
        Boolean isActive,
        UUID portalAddress,
        Instant createdAt,
        Instant updatedAt
) {
}
