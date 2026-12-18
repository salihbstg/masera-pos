package com.maserapos.user.exception;

/** Kendi şifresi, mevcut şifreyi doğrulayan PUT /api/auth/password ile değiştirilir. */
public class SelfPasswordUpdateException extends RuntimeException {
    public SelfPasswordUpdateException() {
        super("Kendi şifrenizi bu işlemle değiştiremezsiniz; şifre değiştirme işlemini kullanın.");
    }
}
