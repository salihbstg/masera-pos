package com.maserapos.security.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {
    private static final int MIN_KEY_BYTES = 32;

    @Value("${security.jwt.secret}")
    private String jwtSecret;

    @Value("${security.jwt.expiration}")
    private long jwtExpirationMillis;

    // Hatalı ayar ilk girişte değil, uygulama açılırken fark edilir. Secret değeri hata mesajına yazılmaz.
    @Bean
    SecretKey secretKey() {
        if (jwtExpirationMillis < 1000) {
            throw new IllegalStateException("security.jwt.expiration en az 1000 ms olmalıdır.");
        }
        byte[] decodedKey;
        try {
            decodedKey = Base64.getDecoder().decode(jwtSecret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("security.jwt.secret geçerli bir Base64 değeri değil.");
        }
        if (decodedKey.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("security.jwt.secret HS256 için en az " + MIN_KEY_BYTES
                    + " byte olmalıdır (Base64 çözüldükten sonra).");
        }
        return new SecretKeySpec(decodedKey, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey secretKey) {
        return new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey secretKey){
        return NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
