package com.maserapos.security.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/**
 * Başarısız girişleri bellekte, sabit zaman penceresiyle sayar (tek sunucu varsayımı; yeniden başlatınca sıfırlanır).
 * Deneme, şifre kontrolünden önce sayılır ve başarılı olursa geri alınır: aynı anda gönderilen istekler sınırı aşamaz.
 * Reddedilen istek sayılmaz, bu yüzden bekleme süresi uzamaz ve hesap kalıcı kilitlenmez.
 */
@Slf4j
@Component
public class LoginRateLimiter {
    // Saldırgan sürekli yeni anahtar üretse de bellek sınırlı kalır.
    static final int MAX_ENTRIES = 100_000;
    private static final int MAX_ACCOUNT_KEY_LENGTH = 100;

    private final LoginRateLimitProperties properties;
    private final Clock clock;
    private final Map<String, Counter> counters = new HashMap<>();

    @Autowired
    public LoginRateLimiter(LoginRateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    LoginRateLimiter(LoginRateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /** IP sınırını kontrol eder; hesap aranmadan önce çağrılır. */
    public void acquireIp(String ip) {
        acquire(ipKey(ip), properties.ip().maxFailures(), properties.ip().window(), "ip");
    }

    /** Hesap sınırlarını kontrol eder; reddedilirse IP sayacındaki deneme de geri alınır. */
    public synchronized void acquireAccount(String ip, String account) {
        try {
            acquire(pairKey(ip, account), properties.accountPerIp().maxFailures(),
                    properties.accountPerIp().window(), "account-per-ip");
            try {
                acquire(accountKey(account), properties.account().maxFailures(),
                        properties.account().window(), "account");
            } catch (TooManyLoginAttemptsException e) {
                release(pairKey(ip, account));
                throw e;
            }
        } catch (TooManyLoginAttemptsException e) {
            release(ipKey(ip));
            throw e;
        }
    }

    /**
     * Başarılı giriş: bu IP'nin bu hesaptaki başarısız denemeleri silinir. Diğer iki sayaçtan yalnızca bu deneme
     * düşülür; aksi hâlde saldırgan kendi hesabıyla giriş yaparak IP sınırını sıfırlayabilirdi.
     */
    public synchronized void succeeded(String ip, String account) {
        counters.remove(pairKey(ip, account));
        release(accountKey(account));
        release(ipKey(ip));
    }

    /** Şifreyle ilgisi olmayan hata (ör. veritabanı kesintisi) başarısız deneme sayılmaz. */
    public synchronized void cancelIp(String ip) {
        release(ipKey(ip));
    }

    public synchronized void cancelAccount(String ip, String account) {
        release(pairKey(ip, account));
        release(accountKey(account));
        release(ipKey(ip));
    }

    private synchronized void acquire(String key, int max, Duration window, String scope) {
        long now = clock.millis();
        Counter counter = counters.get(key);
        if (counter == null || counter.expiresAt <= now) {
            makeRoom(now);
            counter = new Counter(now + window.toMillis());
            counters.put(key, counter);
        }
        if (counter.attempts >= max) {
            // Hesap adı veya IP loglanmaz; istek X-Request-Id ile izlenebilir.
            log.warn("Giriş denemesi sınırı aşıldı: {}", scope);
            throw new TooManyLoginAttemptsException(Math.ceilDiv(counter.expiresAt - now, 1000L));
        }
        counter.attempts++;
    }

    private void release(String key) {
        Counter counter = counters.get(key);
        if (counter != null && --counter.attempts <= 0) {
            counters.remove(key);
        }
    }

    private void makeRoom(long now) {
        if (counters.size() < MAX_ENTRIES) {
            return;
        }
        counters.values().removeIf(c -> c.expiresAt <= now);
        if (counters.size() >= MAX_ENTRIES) {
            // Toplu çıkarma: her yeni kayıtta bütün tabloyu taramamak için en erken dolacak %10 silinir.
            counters.entrySet().stream()
                    .sorted(Comparator.comparingLong(e -> e.getValue().expiresAt))
                    .limit(MAX_ENTRIES / 10)
                    .map(Map.Entry::getKey).toList()
                    .forEach(counters::remove);
        }
    }

    private static String ipKey(String ip) {
        return "ip|" + network(ip);
    }

    private static String accountKey(String account) {
        return "account|" + shorten(account);
    }

    private static String pairKey(String ip, String account) {
        return "pair|" + network(ip) + "|" + shorten(account);
    }

    private static String shorten(String account) {
        return account.length() <= MAX_ACCOUNT_KEY_LENGTH ? account : account.substring(0, MAX_ACCOUNT_KEY_LENGTH);
    }

    // IPv6'da bir abone genellikle bütün /64 bloğuna sahiptir: adres değiştirerek sınırı aşamasın.
    static String network(String ip) {
        if (ip == null || ip.indexOf(':') < 0 || ip.indexOf('.') >= 0) {
            return String.valueOf(ip);
        }
        String address = ip.indexOf('%') >= 0 ? ip.substring(0, ip.indexOf('%')) : ip;
        String[] halves = address.split("::", 2);
        String[] head = halves[0].isEmpty() ? new String[0] : halves[0].split(":");
        StringBuilder prefix = new StringBuilder();
        int tailLength = halves.length < 2 || halves[1].isEmpty() ? 0 : halves[1].split(":").length;
        String[] tail = tailLength == 0 ? new String[0] : halves[1].split(":");
        for (int i = 0; i < 4; i++) {
            String group = i < head.length ? head[i] : i >= 8 - tailLength ? tail[i - (8 - tailLength)] : "0";
            prefix.append(group.replaceFirst("^0+(?!$)", "").toLowerCase(java.util.Locale.ROOT)).append(':');
        }
        return prefix + ":/64";
    }

    private static final class Counter {
        private final long expiresAt;
        private int attempts;

        private Counter(long expiresAt) {
            this.expiresAt = expiresAt;
        }
    }
}
