package com.maserapos.company.dto;

import java.time.Instant;
import java.util.UUID;

public record CompanyResponse(
        UUID uuid,
        String companyName,
        String contactEmail,
        String phone,
        Boolean isActive,
        Instant createdAt,
        Instant updatedAt
) {
}
