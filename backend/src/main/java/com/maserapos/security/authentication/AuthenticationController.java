package com.maserapos.security.authentication;

import com.maserapos.security.authentication.dto.ChangePasswordRequest;
import com.maserapos.security.authentication.dto.LoginRequest;
import com.maserapos.security.authentication.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthenticationController {
    private final AuthenticationService authenticationService;
    private final PasswordChangeService passwordChangeService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authenticationService.login(request, httpRequest.getRemoteAddr()));
    }

    // Başarılı olunca bu istekteki dahil bütün token'lar geçersiz kalır; istemci yeniden giriş yapmalıdır.
    @PutMapping("/password")
    @PreAuthorize("@authz.hasValidAccount()")
    public ResponseEntity<Void> changeOwnPassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        passwordChangeService.changeOwnPassword(request, httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}
