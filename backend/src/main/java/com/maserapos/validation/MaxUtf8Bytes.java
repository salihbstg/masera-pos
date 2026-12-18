package com.maserapos.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Metnin UTF-8 byte uzunluğunu sınırlar. BCrypt 72 byte'tan uzun şifreleri kabul etmez;
 * {@code @Size} karakter saydığı için "ş" gibi çok byte'lı karakterlerde tek başına yetmez.
 * {@code null} geçerli sayılır (zorunluluk için {@code @NotBlank}/{@code @NotNull} kullanılır).
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {

    int value();

    String message() default "Değer en fazla {value} byte olabilir.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
