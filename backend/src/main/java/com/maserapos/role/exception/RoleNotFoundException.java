package com.maserapos.role.exception;

public class RoleNotFoundException extends RuntimeException {

    public RoleNotFoundException() {
        super("Rol bulunamadı.");
    }
}
