package com.maserapos.role.exception;

public class RoleCompanyNotFoundException extends RuntimeException {

    public RoleCompanyNotFoundException() {
        super("Şirket bulunamadı.");
    }
}
