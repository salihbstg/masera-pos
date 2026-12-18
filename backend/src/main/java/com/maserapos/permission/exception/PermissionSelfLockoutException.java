package com.maserapos.permission.exception;

public class PermissionSelfLockoutException extends RuntimeException {

    public PermissionSelfLockoutException() {
        super("Kendi izin yönetimi yetkinizi kaldıramazsınız.");
    }
}
