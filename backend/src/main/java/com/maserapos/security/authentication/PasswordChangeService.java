package com.maserapos.security.authentication;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.service.AuditLogService;
import com.maserapos.security.authentication.dto.ChangePasswordRequest;
import com.maserapos.security.ratelimit.LoginRateLimiter;
import com.maserapos.user.entity.User;
import com.maserapos.user.exception.UserNotFoundException;
import com.maserapos.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Kullanıcının kendi şifresini değiştirmesi (şirket sahibi dahil). Hedef yalnızca JWT'den okunur; başkasının
 * şifresi bu yolla değiştirilemez. Mevcut şifre istenir: ele geçirilmiş bir token hesabı kalıcı olarak alamaz.
 */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final PasswordEncoder passwordEncoder;
    private final LoginRateLimiter rateLimiter;
    private final AuditLogService auditLogService;

    @Transactional
    public void changeOwnPassword(ChangePasswordRequest request, String clientIp) {
        UUID userUuid = currentUserService.getCurrentUserUuid();
        // Girişle aynı sayaçlar: token'ı ele geçiren biri mevcut şifreyi burada sınırsız deneyemez.
        String account = userUuid.toString();
        rateLimiter.acquireIp(clientIp);
        rateLimiter.acquireAccount(clientIp, account);
        try {
            change(userUuid, request);
            rateLimiter.succeeded(clientIp, account);
        } catch (InvalidCurrentPasswordException e) {
            throw e;
        } catch (RuntimeException e) {
            rateLimiter.cancelAccount(clientIp, account);
            throw e;
        }
    }

    private void change(UUID userUuid, ChangePasswordRequest request) {
        User user = userRepository.findByUuidAndCompany_Uuid(userUuid, currentUserService.getCurrentCompanyUuid())
                .orElseThrow(UserNotFoundException::new);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new InvalidCurrentPasswordException();
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
        userRepository.incrementTokenVersion(userUuid);
        auditLogService.record(AuditAction.USER_UPDATED, AuditEntityType.USER, userUuid,
                Map.of("usernameChanged", false, "passwordChanged", true));
    }
}
