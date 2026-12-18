package com.maserapos.permission.exception;

import java.util.Collection;

public class ConflictingPermissionException extends RuntimeException {

    public ConflictingPermissionException(Collection<String> codes) {
        super("Aynı izin hem verilip hem reddedilemez: " + String.join(", ", codes));
    }
}
