package com.maserapos.user.exception;

public class SelfDeactivationException extends RuntimeException {

    public SelfDeactivationException() {
        super("Kendi hesabınızı pasifleştiremezsiniz.");
    }
}
