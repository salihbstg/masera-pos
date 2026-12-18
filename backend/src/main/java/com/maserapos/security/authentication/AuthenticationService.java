package com.maserapos.security.authentication;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.security.authentication.dto.LoginRequest;
import com.maserapos.security.authentication.dto.LoginResponse;
import com.maserapos.security.jwt.JwtService;
import com.maserapos.security.ratelimit.LoginRateLimiter;
import com.maserapos.user.entity.User;
import com.maserapos.user.repository.UserRepository;
import com.maserapos.validation.EmailNormalizer;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    @Value("${security.jwt.expiration}")
    private long expirationMillis;

    private static final String OWNER_USERNAME = "owner";
    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;

    // Kullanıcı bulunamadığında da BCrypt çalıştırılır: cevap süresi hesabın varlığını ele vermez.
    private String dummyPasswordHash;

    @PostConstruct
    void initDummyPasswordHash() {
        dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request, String clientIp) {
        rateLimiter.acquireIp(clientIp);
        User user;
        try {
            user = findActiveUser(request).orElse(null);
        } catch (RuntimeException e) {
            rateLimiter.cancelIp(clientIp);
            throw e;
        }

        String account = accountKey(request, user);
        rateLimiter.acquireAccount(clientIp, account);
        try {
            LoginResponse response = authenticate(request, user);
            rateLimiter.succeeded(clientIp, account);
            return response;
        } catch (BadCredentialsException e) {
            throw e;
        } catch (RuntimeException e) {
            rateLimiter.cancelAccount(clientIp, account);
            throw e;
        }
    }

    // Bulunan hesap UUID ile sayılır: yazım farkı ya da e-posta/portal yolu değiştirilerek yeni hak kazanılamaz.
    // Bulunamayan hesap da aynı sınırlara tabidir; 429 cevabı hesabın varlığını ele vermez.
    private String accountKey(LoginRequest request, User user) {
        return user != null
                ? user.getUuid().toString()
                : request.portalAddress() + "|" + EmailNormalizer.normalize(request.identifier());
    }

    private LoginResponse authenticate(LoginRequest request, User user) {
        // BCrypt 72 byte'tan uzun şifreyi işleyemez; böyle bir şifre hiçbir kullanıcının şifresi olamaz.
        // Doğrulama hatası (400) yerine diğer hatalı girişlerle aynı 401 döner: uzunluk sınırı sızdırılmaz.
        boolean passwordMatches = !exceedsBcryptLimit(request.password())
                && passwordEncoder.matches(request.password(), user == null ? dummyPasswordHash : user.getPassword());
        if (user == null || !passwordMatches) {
            throw new BadCredentialsException("Kullanıcı bilgileri hatalı.");
        }

        return new LoginResponse(
                jwtService.generateToken(user),
                "Bearer",
                Duration.ofMillis(expirationMillis).toSeconds()
        );
    }

    // portalAddress varsa identifier kullanıcı adıdır; yoksa şirket e-postasıdır ve owner kullanıcısı aranır.
    private Optional<User> findActiveUser(LoginRequest request) {
        boolean ownerLogin = request.portalAddress() == null;
        Optional<Company> company = ownerLogin
                ? companyRepository.findByContactEmail(EmailNormalizer.normalize(request.identifier()))
                : companyRepository.findByPortalAddress(request.portalAddress());

        return company
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                .flatMap(c -> userRepository.findByCompany_UuidAndUsernameIgnoreCase(
                        c.getUuid(), ownerLogin ? OWNER_USERNAME : request.identifier()))
                .filter(u -> Boolean.TRUE.equals(u.getIsActive()));
    }

    private boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES;
    }
}
