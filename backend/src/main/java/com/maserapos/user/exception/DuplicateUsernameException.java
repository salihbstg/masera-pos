package com.maserapos.user.exception;

public class DuplicateUsernameException extends RuntimeException {

    public DuplicateUsernameException() {
        super("Bu şirkette aynı kullanıcı adı zaten var.");
    }
}
