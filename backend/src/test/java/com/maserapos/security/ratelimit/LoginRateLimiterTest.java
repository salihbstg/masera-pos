package com.maserapos.security.ratelimit;

import com.maserapos.security.ratelimit.LoginRateLimitProperties.Account;
import com.maserapos.security.ratelimit.LoginRateLimitProperties.AccountPerIp;
import com.maserapos.security.ratelimit.LoginRateLimitProperties.Ip;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class LoginRateLimiterTest {

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    // hesap+IP: 3 / 1 dk, IP: 6 / 1 dk, hesap: 5 / 10 dk
    private final LoginRateLimiter limiter = new LoginRateLimiter(new LoginRateLimitProperties(
            new AccountPerIp(3, Duration.ofMinutes(1)), new Ip(6, Duration.ofMinutes(1)), new Account(5, Duration.ofMinutes(10))), clock);

    private void fail(String ip, String account) {
        limiter.acquireIp(ip);
        limiter.acquireAccount(ip, account);
    }

    private void assertBlocked(String ip, String account) {
        assertThatThrownBy(() -> fail(ip, account)).isInstanceOf(TooManyLoginAttemptsException.class);
    }

    private void assertAllowed(String ip, String account) {
        assertThatCode(() -> fail(ip, account)).doesNotThrowAnyException();
    }

    @Test
    void blocksAfterLimit_andUnblocksWhenWindowEnds_evenIfClientKeepsTrying() {
        for (int i = 0; i < 3; i++) {
            fail("1.1.1.1", "ali");
        }
        clock.now = clock.now.plusSeconds(20);
        for (int i = 0; i < 50; i++) {
            var ex = catchThrowableOfType(TooManyLoginAttemptsException.class, () -> fail("1.1.1.1", "ali"));
            assertThat(ex.getRetryAfterSeconds()).isEqualTo(40);
        }
        // Reddedilen istekler IP sayacını da doldurmaz: aynı ağdaki başka kullanıcı etkilenmez.
        assertAllowed("1.1.1.1", "veli");

        clock.now = clock.now.plusSeconds(40);
        assertAllowed("1.1.1.1", "ali");
    }

    @Test
    void changingIdentifierFromOneIp_isStoppedByIpLimit() {
        for (int i = 0; i < 6; i++) {
            fail("1.1.1.1", "user" + i);
        }
        assertBlocked("1.1.1.1", "user-new");
        assertAllowed("2.2.2.2", "user-new");
    }

    @Test
    void changingIpForOneAccount_isStoppedByAccountLimit() {
        for (int i = 0; i < 5; i++) {
            fail("1.1.1." + i, "ali");
        }
        assertBlocked("9.9.9.9", "ali");
        assertAllowed("9.9.9.9", "veli");
    }

    @Test
    void success_resetsAccountFromThatIp_butNotOtherFailuresOfIp() {
        fail("1.1.1.1", "ali");
        fail("1.1.1.1", "ali");
        fail("1.1.1.1", "ali-correct-password-next");
        limiter.succeeded("1.1.1.1", "ali-correct-password-next");
        fail("1.1.1.1", "ali");
        assertBlocked("1.1.1.1", "ali");

        // IP'nin 3 başarısız denemesi duruyor: kendi hesabıyla giriş yapmak sınırı sıfırlamaz.
        fail("1.1.1.1", "b");
        fail("1.1.1.1", "c");
        fail("1.1.1.1", "d");
        assertBlocked("1.1.1.1", "e");
    }

    @Test
    void cancelledAttempts_areNotCounted() {
        for (int i = 0; i < 20; i++) {
            fail("1.1.1.1", "ali");
            limiter.cancelAccount("1.1.1.1", "ali");
            limiter.acquireIp("1.1.1.1");
            limiter.cancelIp("1.1.1.1");
        }
        assertAllowed("1.1.1.1", "ali");
    }

    @Test
    void parallelAttempts_cannotExceedLimit() {
        AtomicInteger allowed = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 200; i++) {
                pool.submit(() -> {
                    try {
                        fail("1.1.1.1", "ali");
                        allowed.incrementAndGet();
                    } catch (TooManyLoginAttemptsException ignored) {
                        // beklenen
                    }
                });
            }
        }
        // IP sınırı geçici olarak dolduğunda da istek reddedilir; izin verilen sayısı asla 3'ü aşmaz.
        assertThat(allowed.get()).isEqualTo(3);
    }

    @Test
    void memoryStaysBounded() {
        for (int i = 0; i < LoginRateLimiter.MAX_ENTRIES + 5_000; i++) {
            limiter.acquireIp("ip" + i);
        }
        assertThat(limiter).extracting("counters").asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .hasSizeLessThanOrEqualTo(LoginRateLimiter.MAX_ENTRIES);
    }

    @Test
    void ipv6AddressesOfOneNetwork_shareTheLimit() {
        assertThat(LoginRateLimiter.network("2001:db8:1:2:aaaa::1")).isEqualTo(LoginRateLimiter.network("2001:0DB8:1:2:0:0:0:99"));
        assertThat(LoginRateLimiter.network("2001:db8:1:2::1")).isNotEqualTo(LoginRateLimiter.network("2001:db8:1:3::1"));
        assertThat(LoginRateLimiter.network("2001:db8::1")).isEqualTo(LoginRateLimiter.network("2001:db8:0:0:5::"));
        assertThat(LoginRateLimiter.network("10.0.0.1")).isEqualTo("10.0.0.1");
    }
}
