package com.maserapos.security.authentication;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Kimliği doğrulanmış JWT'den kullanıcı ve şirket UUID'sini okur.
 * Eksik/bozuk kimlik verisi 500 yerine AuthenticationException (HTTP 401) olarak reddedilir.
 */
@Service
public class CurrentUserService {
    private JwtAuthenticationToken getCurrentAuthentication() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        // İstek JWT üzerinden doğrulanmamışsa reddedilir.
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AuthenticationCredentialsNotFoundException("Authenticated JWT bulunamadı.");
        }

        return jwtAuthentication;
    }

    public UUID getCurrentUserUuid() {
        String userUuid = getCurrentAuthentication()
                .getToken()
                .getSubject();

        return parseUuid(userUuid, "sub");
    }

    // JWT içerisindeki companyId claim'inden şirket UUID'sini alır.
    public UUID getCurrentCompanyUuid() {
        String companyUuid = getCurrentAuthentication()
                .getToken()
                .getClaimAsString("companyId");

        return parseUuid(companyUuid, "companyId");
    }

    // Token üretildiğinde kullanıcının sahip olduğu sürüm; güncelliğini AuthorizationService denetler.
    public int getCurrentTokenVersion() {
        Object version = getCurrentAuthentication().getToken().getClaims().get("tokenVersion");
        if (!(version instanceof Number number)) {
            throw new InvalidBearerTokenException("JWT 'tokenVersion' claim'i eksik veya geçersiz.");
        }
        return number.intValue();
    }

    private UUID parseUuid(String value, String claimName) {
        if (value == null || value.isBlank()) {
            throw new InvalidBearerTokenException("JWT '" + claimName + "' claim'i eksik.");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new InvalidBearerTokenException("JWT '" + claimName + "' claim'i geçerli bir UUID değil.");
        }
    }
}
