package com.maserapos.permission;

/**
 * Sistemdeki izin kodları. Katalog permissions tablosundadır ve yalnızca migration ile değişir;
 * buradaki liste onunla aynı olmalıdır (PermissionCatalogIntegrationTest doğrular).
 */
public enum PermissionCode {
    COMPANY_READ, COMPANY_UPDATE, COMPANY_DEACTIVATE, COMPANY_ACTIVATE,
    USER_READ, USER_CREATE, USER_UPDATE, USER_DEACTIVATE, USER_ACTIVATE, USER_PERMISSION_MANAGE,
    ROLE_READ, ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE, ROLE_PERMISSION_MANAGE,
    PERMISSION_READ,
    AUDIT_READ
}
