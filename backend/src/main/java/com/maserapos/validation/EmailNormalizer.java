package com.maserapos.validation;

import java.util.Locale;

/**
 * E-posta yazılırken ve aranırken aynı biçime çevrilir; böylece sorgu düz eşitlikle benzersiz indeksi kullanır.
 * Locale.ROOT: Türkçe dil ayarında 'I' harfinin 'ı' olmasını engeller.
 */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
