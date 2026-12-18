package com.maserapos.user.exception;

public class UserCompanyNotFoundException extends RuntimeException {

    public UserCompanyNotFoundException() {
        super("Şirket bulunamadı.");
    }
}
