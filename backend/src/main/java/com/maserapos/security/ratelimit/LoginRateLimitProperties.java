package com.maserapos.security.ratelimit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Üç ayrı başarısız deneme sınırı. Varsayılanların gerekçesi docs/SECURITY.md içindedir. */
@Validated
@ConfigurationProperties("security.login-rate-limit")
public record LoginRateLimitProperties(
        @Valid @DefaultValue AccountPerIp accountPerIp,
        @Valid @DefaultValue Ip ip,
        @Valid @DefaultValue Account account
) {
    /** Aynı IP'den aynı hesaba. */
    public record AccountPerIp(@Min(1) @DefaultValue("5") int maxFailures,
                               @NotNull @DefaultValue("5m") Duration window) {
    }

    /** Aynı IP'den, hangi hesap denenirse denensin. */
    public record Ip(@Min(1) @DefaultValue("30") int maxFailures,
                     @NotNull @DefaultValue("5m") Duration window) {
    }

    /** Aynı hesaba, hangi IP'den gelirse gelsin. */
    public record Account(@Min(1) @DefaultValue("30") int maxFailures,
                          @NotNull @DefaultValue("15m") Duration window) {
    }
}
