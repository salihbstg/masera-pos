package com.maserapos.permission.service;

import com.maserapos.permission.PermissionCode;
import com.maserapos.permission.repository.PermissionRepository;
import com.maserapos.permission.repository.PermissionRepository.AccessDecision;
import com.maserapos.security.authentication.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Yetkilendirmenin tek noktası; controller'larda {@code @PreAuthorize("@authz.has('USER_READ')")} ile çağrılır.
 * Her istekte veritabanından karar verir (önbellek yok). Sorgu hata verirse exception yayılır, erişim verilmez.
 */
@Service("authz")
@RequiredArgsConstructor
public class AuthorizationService {
    private final PermissionRepository permissionRepository;
    private final CurrentUserService currentUserService;

    @Transactional(readOnly = true)
    public boolean has(String code) {
        return Boolean.TRUE.equals(decide(PermissionCode.valueOf(code)).getPermitted());
    }

    /**
     * İzin gerektirmeyen, kullanıcının yalnızca kendi hesabıyla ilgili işlemleri içindir. Pasif kullanıcı/şirket
     * ve eski token kontrolleri burada da geçerlidir; hangi iznin sorulduğu sonucu etkilemez.
     */
    @Transactional(readOnly = true)
    public boolean hasValidAccount() {
        decide(PermissionCode.USER_READ);
        return true;
    }

    private AccessDecision decide(PermissionCode permission) {
        AccessDecision decision = permissionRepository
                .decide(currentUserService.getCurrentUserUuid(), currentUserService.getCurrentCompanyUuid(), permission.name())
                .orElseThrow(() -> new DisabledException("Token'daki kullanıcı veya şirket bulunamadı."));

        // Pasifleştirme, süresi dolmamış token'ı da hemen geçersiz kılar (401).
        if (!Boolean.TRUE.equals(decision.getUserActive())) {
            throw new DisabledException("Kullanıcı pasif.");
        }
        // Şifre değişikliği, önceden verilmiş bütün token'ları geçersiz kılar (401).
        if (decision.getTokenVersion() != currentUserService.getCurrentTokenVersion()) {
            throw new CredentialsExpiredException("Token, şifre değişikliğinden önce verilmiş.");
        }
        // Tek istisna: pasif şirketi, yetkili kullanıcısı yeniden aktifleştirebilir.
        if (!Boolean.TRUE.equals(decision.getCompanyActive()) && permission != PermissionCode.COMPANY_ACTIVATE) {
            throw new DisabledException("Şirket pasif.");
        }
        return decision;
    }
}
