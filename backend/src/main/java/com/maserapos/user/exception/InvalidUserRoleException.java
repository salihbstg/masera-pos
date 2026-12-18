package com.maserapos.user.exception;

public class InvalidUserRoleException extends RuntimeException {

    public InvalidUserRoleException() {
        super("Rol bu şirkete ait değil.");
    }
}
