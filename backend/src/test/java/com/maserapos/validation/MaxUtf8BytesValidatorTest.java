package com.maserapos.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MaxUtf8BytesValidatorTest {

    private record Sample(@MaxUtf8Bytes(72) String value) {
    }

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private boolean valid(String value) {
        return validator.validate(new Sample(value)).isEmpty();
    }

    @Test
    void null_isValid() {
        assertThat(valid(null)).isTrue();
    }

    @Test
    void asciiExactly72Bytes_isValid() {
        assertThat(valid("x".repeat(72))).isTrue();
    }

    @Test
    void asciiOver72Bytes_isInvalid() {
        assertThat(valid("x".repeat(73))).isFalse();
    }

    @Test
    void twoByteCharsExactly72Bytes_isValid() {
        assertThat(valid("ş".repeat(36))).isTrue();
    }

    @Test
    void twoByteCharsOver72BytesButUnder72Chars_isInvalid() {
        assertThat("ş".repeat(37)).hasSize(37);
        assertThat(valid("ş".repeat(37))).isFalse();
    }

    @Test
    void fourByteEmoji_isCountedInBytes() {
        assertThat(valid("😀".repeat(18))).isTrue();
        assertThat(valid("😀".repeat(19))).isFalse();
    }
}
