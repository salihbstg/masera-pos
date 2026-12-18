package com.maserapos.role.exception;

/** Şirket sahibinin hesabı ve OWNER rolü sıradan kullanıcı/rol işlemleriyle değiştirilemez. */
public class OwnerProtectedException extends RuntimeException {

    private OwnerProtectedException(String message) {
        super(message);
    }

    public static OwnerProtectedException account() {
        return new OwnerProtectedException("Şirket sahibinin hesabı bu işlemle değiştirilemez.");
    }

    public static OwnerProtectedException role() {
        return new OwnerProtectedException("OWNER rolü korunur; oluşturulamaz, değiştirilemez veya silinemez.");
    }

    public static OwnerProtectedException alreadyExists() {
        return new OwnerProtectedException("Şirketin zaten bir sahibi var.");
    }
}
