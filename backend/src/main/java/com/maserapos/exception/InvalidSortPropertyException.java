package com.maserapos.exception;

public class InvalidSortPropertyException extends RuntimeException {

    public InvalidSortPropertyException(String property) {
        super("Geçersiz sıralama alanı: " + property);
    }
}
