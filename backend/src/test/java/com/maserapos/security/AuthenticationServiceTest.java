package com.maserapos.security;

import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.security.authentication.AuthenticationService;
import com.maserapos.security.authentication.dto.LoginRequest;
import com.maserapos.security.jwt.JwtService;
import com.maserapos.security.ratelimit.LoginRateLimiter;
import com.maserapos.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {

    @Test
    void unknownAccount_stillRunsPasswordHash_soTimingDoesNotRevealExistence() {
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(any())).thenReturn("dummy-hash");
        var service = new AuthenticationService(mock(CompanyRepository.class), mock(UserRepository.class), encoder, mock(JwtService.class), mock(LoginRateLimiter.class));
        ReflectionTestUtils.invokeMethod(service, "initDummyPasswordHash");

        assertThatThrownBy(() -> service.login(new LoginRequest(null, "nobody@example.com", "password123"), "127.0.0.1"))
                .isInstanceOf(BadCredentialsException.class);

        verify(encoder).matches("password123", "dummy-hash");
    }
}
