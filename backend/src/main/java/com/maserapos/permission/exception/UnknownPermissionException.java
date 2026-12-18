package com.maserapos.permission.exception;

import java.util.Collection;

public class UnknownPermissionException extends RuntimeException {

    public UnknownPermissionException(Collection<String> codes) {
        super("Bilinmeyen izin kodu: " + String.join(", ", codes));
    }
}
