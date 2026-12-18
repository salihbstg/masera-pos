package com.maserapos.user.exception;

public class UserRoleNotFoundException extends RuntimeException {

    public UserRoleNotFoundException() {
        super("Rol bulunamadı.");
    }
}
