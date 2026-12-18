package com.maserapos.support;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Gerçek PostgreSQL üzerinde (Flyway migration'ları ile oluşturulan şema) çalışan JPA testleri.
 * Gömülü veritabanına geçiş kapatılır; her test kendi transaction'ında çalışır ve rollback edilir.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public @interface PostgresRepositoryTest {
}
