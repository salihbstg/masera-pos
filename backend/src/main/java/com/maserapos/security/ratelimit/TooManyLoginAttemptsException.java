package com.maserapos.security.ratelimit;

import lombok.Getter;

@Getter
public class TooManyLoginAttemptsException extends RuntimeException {
    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(long retryAfterSeconds) {
        super("Çok fazla başarısız giriş denemesi. Lütfen daha sonra tekrar deneyin.");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
