package com.maserapos.security;

import com.maserapos.security.jwt.JwtConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtConfigTest {

    private static String key(int bytes) {
        return Base64.getEncoder().encodeToString(new byte[bytes]);
    }

    private ApplicationContextRunner runner(String secret, String expiration) {
        return new ApplicationContextRunner().withUserConfiguration(JwtConfig.class)
                .withPropertyValues("security.jwt.secret=" + secret, "security.jwt.expiration=" + expiration);
    }

    @Test
    void key32Bytes_starts() {
        runner(key(32), "900000").run(context -> assertThat(context).hasNotFailed().hasSingleBean(JwtDecoder.class));
    }

    @Test
    void key31Bytes_failsAtStartup() {
        runner(key(31), "900000").run(context -> assertThat(context).getFailure().rootCause()
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("en az 32 byte"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not base64 at all!!"})
    void emptyOrInvalidBase64_failsAtStartupWithoutLeakingValue(String secret) {
        runner(secret, "900000").run(context -> assertThat(context).getFailure().rootCause()
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("not base64 at all"));
    }

    @Test
    void missingSecret_failsAtStartup() {
        new ApplicationContextRunner().withUserConfiguration(JwtConfig.class)
                .withPropertyValues("security.jwt.expiration=900000")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void nonPositiveExpiration_failsAtStartup() {
        runner(key(32), "0").run(context -> assertThat(context).hasFailed());
    }
}
