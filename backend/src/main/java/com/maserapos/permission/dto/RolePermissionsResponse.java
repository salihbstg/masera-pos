package com.maserapos.permission.dto;

import java.util.List;
import java.util.UUID;

public record RolePermissionsResponse(UUID roleUuid, List<String> permissions) {
}
