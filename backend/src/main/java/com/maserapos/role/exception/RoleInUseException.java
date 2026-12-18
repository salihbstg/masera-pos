package com.maserapos.role.exception;

public class RoleInUseException extends RuntimeException {

    public RoleInUseException() {
        super("Bu role atanmış kullanıcılar var, silinemez.");
    }
}
