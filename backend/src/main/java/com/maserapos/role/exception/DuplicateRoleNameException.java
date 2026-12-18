package com.maserapos.role.exception;

public class DuplicateRoleNameException extends RuntimeException {

    public DuplicateRoleNameException() {
        super("Bu şirkette aynı isimde bir rol zaten var.");
    }
}
