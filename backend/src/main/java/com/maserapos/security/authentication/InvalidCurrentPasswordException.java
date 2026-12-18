package com.maserapos.security.authentication;

/** Oturum geçerlidir, yalnızca girilen mevcut şifre yanlıştır: istemci çıkış yapmasın diye 401 değil 400 döner. */
public class InvalidCurrentPasswordException extends RuntimeException {
    public InvalidCurrentPasswordException() {
        super("Mevcut şifre hatalı.");
    }
}
