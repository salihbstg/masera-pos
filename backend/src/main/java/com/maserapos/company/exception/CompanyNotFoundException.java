package com.maserapos.company.exception;

public class CompanyNotFoundException extends RuntimeException {

    public CompanyNotFoundException() {
        super("Şirket bulunamadı.");
    }
}
