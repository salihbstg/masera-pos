package com.maserapos.permission.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

/** Rolün izin kümesinin tamamı: listede olmayan izinler kaldırılır. */
public record RolePermissionsRequest(
        @NotNull(message = "İzin listesi boş olamaz.")
        Set<@NotNull(message = "İzin kodu boş olamaz.") String> permissions
) {
}
