package com.maserapos.security;

import com.maserapos.security.authentication.CurrentUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserServiceTest {

    private final CurrentUserService service = new CurrentUserService();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateWith(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    private Jwt jwt(String subject, String companyId) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .claim("role", "OWNER");
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.build();
    }

    @Test
    void getCurrentUserUuid_readsSubjectClaim() {
        UUID user = UUID.randomUUID();
        authenticateWith(jwt(user.toString(), UUID.randomUUID().toString()));

        assertThat(service.getCurrentUserUuid()).isEqualTo(user);
    }

    @Test
    void getCurrentCompanyUuid_readsCompanyIdClaim_notSubject() {
        UUID user = UUID.randomUUID();
        UUID company = UUID.randomUUID();
        authenticateWith(jwt(user.toString(), company.toString()));

        assertThat(service.getCurrentCompanyUuid()).isEqualTo(company).isNotEqualTo(user);
    }

    @Test
    void withoutAuthentication_isRejectedAsAuthenticationException() {
        assertThatThrownBy(service::getCurrentUserUuid).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void nonJwtAuthentication_isRejected() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", "pw"));

        assertThatThrownBy(service::getCurrentUserUuid).isInstanceOf(AuthenticationException.class);
        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void tokenWithoutCompanyIdClaim_isRejectedAsInvalidToken() {
        authenticateWith(jwt(UUID.randomUUID().toString(), null));

        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void tokenWithBlankCompanyIdClaim_isRejectedAsInvalidToken() {
        authenticateWith(jwt(UUID.randomUUID().toString(), "  "));

        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void tokenWithMalformedCompanyIdClaim_isRejectedAsInvalidToken() {
        authenticateWith(jwt(UUID.randomUUID().toString(), "not-a-uuid"));

        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void tokenWithoutSubject_isRejectedAsInvalidToken() {
        authenticateWith(jwt(null, UUID.randomUUID().toString()));

        assertThatThrownBy(service::getCurrentUserUuid).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void tokenWithMalformedSubject_isRejectedAsInvalidToken() {
        authenticateWith(jwt("not-a-uuid", UUID.randomUUID().toString()));

        assertThatThrownBy(service::getCurrentUserUuid).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void tokenWithoutTokenVersionClaim_isRejectedAsInvalidToken() {
        authenticateWith(jwt(UUID.randomUUID().toString(), UUID.randomUUID().toString()));

        assertThatThrownBy(service::getCurrentTokenVersion).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void validSubjectDoesNotMakeInvalidCompanyIdAcceptable_andViceVersa() {
        authenticateWith(jwt(UUID.randomUUID().toString(), "garbage"));

        assertThat(service.getCurrentUserUuid()).isNotNull();
        assertThatThrownBy(service::getCurrentCompanyUuid).isInstanceOf(InvalidBearerTokenException.class);
    }
}
