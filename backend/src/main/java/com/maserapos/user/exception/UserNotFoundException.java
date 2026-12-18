package com.maserapos.user.exception;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException() {
        super("Kullanıcı bulunamadı.");
    }
}
