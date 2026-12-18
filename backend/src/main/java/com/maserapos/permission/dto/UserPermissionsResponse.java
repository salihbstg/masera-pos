package com.maserapos.permission.dto;

import java.util.List;
import java.util.UUID;

public record UserPermissionsResponse(UUID userUuid, List<String> grants, List<String> denies, List<String> effective) {
}
