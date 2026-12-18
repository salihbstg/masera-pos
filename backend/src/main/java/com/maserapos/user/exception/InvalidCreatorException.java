package com.maserapos.user.exception;

public class InvalidCreatorException extends RuntimeException {

    public InvalidCreatorException() {
        super("Oluşturan kullanıcı aynı şirkete ait olmalıdır.");
    }
}
