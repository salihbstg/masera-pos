package com.maserapos.security;

import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Gerçek login → gerçek JWT (imza + süre doğrulaması dahil) → korumalı endpoint akışını uçtan uca doğrular.
 * Diğer entegrasyon testleri JWT'yi spring-security-test ile simüle eder; burada simülasyon yoktur.
 */
@Import(AuthenticationIntegrationTest.WhoAmIController.class)
class AuthenticationIntegrationTest extends AbstractIntegrationTest {

    /** Yalnızca test: CurrentUserService değerlerini ve Spring Security authority'lerini dışarı verir. */
    @RestController
    static class WhoAmIController {
        @Autowired
        private CurrentUserService currentUserService;

        @GetMapping("/test/whoami")
        Map<String, Object> whoAmI(Authentication authentication) {
            return Map.of(
                    "userUuid", currentUserService.getCurrentUserUuid().toString(),
                    "companyUuid", currentUserService.getCurrentCompanyUuid().toString(),
                    "authorities", authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        }
    }

    @Autowired
    private JwtDecoder jwtDecoder;
    @Autowired
    private JwtEncoder jwtEncoder;

    private UUID portalAddressOf(UUID companyUuid) {
        return jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, companyUuid);
    }

    private MvcResult login(Object body) throws Exception {
        return mockMvc.perform(postJson("/api/auth/login", body)).andReturn();
    }

    private String loginAsOwner(UUID companyUuid) throws Exception {
        MvcResult result = login(map("portalAddress", portalAddressOf(companyUuid), "identifier", "owner", "password", "password123"));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return body(result).get("accessToken").asString();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- Login ----------

    @Test
    void login_withoutJwt_isAllowedAndReturnsBearerToken() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "owner", "password", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
    }

    @Test
    void login_withCompanyEmailAndNoPortalAddress_logsInAsOwner() throws Exception {
        createCompany("Masera Cafe", "info@masera.com");

        MvcResult result = login(map("identifier", "info@masera.com", "password", "password123"));

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void login_regularUserWithPortalAddress_returnsTokenOfThatUser() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID user = createUser(companyUuid, createRole(companyUuid, "waiter"), "ali");

        MvcResult result = login(map("portalAddress", portalAddressOf(companyUuid), "identifier", "ali", "password", "password123"));

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(jwtDecoder.decode(body(result).get("accessToken").asString()).getSubject()).isEqualTo(user.toString());
    }

    @Test
    void login_usernameInDifferentCaseOfLetterI_logsIn() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        createUser(companyUuid, createRole(companyUuid, "waiter"), "Isik");
        UUID portal = portalAddressOf(companyUuid);

        assertThat(login(map("portalAddress", portal, "identifier", "ISIK", "password", "password123"))
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(login(map("portalAddress", portal, "identifier", "isik", "password", "password123"))
                .getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void login_companyEmailInDifferentCase_logsInAsOwner() throws Exception {
        createCompany("Masera Cafe", "info@masera.com");

        assertThat(login(map("identifier", "INFO@MASERA.COM", "password", "password123"))
                .getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "owner", "password", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_unknownUser_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "nobody", "password", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_inactiveUser_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID ali = createUser(companyUuid, createRole(companyUuid, "waiter"), "ali");
        jdbc.update("update users set is_active = false where uuid = ?", ali);

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "ali", "password", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_inactiveCompany_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        jdbc.update("update companies set is_active = false where uuid = ?", companyUuid);

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "owner", "password", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_userOfAnotherCompanyPortal_returns401() throws Exception {
        UUID companyA = createCompany("Company A", "a@example.com");
        UUID companyB = createCompany("Company B", "b@example.com");
        createUser(companyB, createRole(companyB, "waiter"), "ali");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyA), "identifier", "ali", "password", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_passwordOver72Bytes_returns401IndistinguishableFromWrongPassword() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID portal = portalAddressOf(companyUuid);

        MvcResult tooLong = login(map("portalAddress", portal, "identifier", "owner", "password", "ş".repeat(40)));
        MvcResult wrong = login(map("portalAddress", portal, "identifier", "owner", "password", "wrong-password"));

        assertThat(tooLong.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(tooLong).get("message").asString()).isEqualTo(body(wrong).get("message").asString());
        assertThat(body(tooLong).has("validationErrors")).isFalse();
        assertThat(tooLong.getResponse().getContentAsString()).doesNotContain("byte");
    }

    @Test
    void login_passwordOver72BytesWithoutPortalAddress_returns401() throws Exception {
        createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login", map("identifier", "info@masera.com", "password", "x".repeat(200))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_passwordOver72BytesForUnknownUser_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "nobody", "password", "x".repeat(200))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_userWithExactly72BytePassword_canLogIn() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID roleUuid = createRole(companyUuid, "waiter");
        String password = "ş".repeat(36);
        mockMvc.perform(postJsonAs(companyUuid, "/api/users",
                        map("username", "ali", "password", password, "roleUuid", roleUuid)))
                .andExpect(status().isCreated());

        MvcResult result = login(map("portalAddress", portalAddressOf(companyUuid), "identifier", "ali", "password", password));

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void login_blankPassword_returns400() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(postJson("/api/auth/login",
                        map("portalAddress", portalAddressOf(companyUuid), "identifier", "owner", "password", " ")))
                .andExpect(status().isBadRequest());
    }

    // ---------- Token içeriği ----------

    @Test
    void issuedToken_containsUserSubjectCompanyIdAndRoleClaims() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        Jwt jwt = jwtDecoder.decode(loginAsOwner(companyUuid));

        assertThat(jwt.getSubject()).isEqualTo(ownerUserOf(companyUuid).toString());
        assertThat(jwt.getClaimAsString("companyId")).isEqualTo(companyUuid.toString());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("OWNER");
        assertThat(jwt.<Number>getClaim("tokenVersion").intValue()).isZero();
        assertThat(jwt.getClaims()).containsOnlyKeys("sub", "companyId", "role", "tokenVersion", "iat", "exp");
        assertThat(jwt.getExpiresAt()).isAfter(Instant.now())
                .isEqualTo(jwt.getIssuedAt().plusSeconds(900));
    }

    // ---------- Token → CurrentUserService / authority ----------

    @Test
    void realToken_isReadByCurrentUserServiceAndConvertedToRoleAuthority() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        String token = loginAsOwner(companyUuid);

        mockMvc.perform(get("/test/whoami").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userUuid").value(ownerUserOf(companyUuid).toString()))
                .andExpect(jsonPath("$.companyUuid").value(companyUuid.toString()))
                .andExpect(jsonPath("$.authorities").value(hasItem("ROLE_OWNER")));
    }

    @Test
    void realToken_ofRegularUser_carriesItsOwnRoleAuthority() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        createUser(companyUuid, createRole(companyUuid, "waiter"), "ali");
        MvcResult result = login(map("portalAddress", portalAddressOf(companyUuid), "identifier", "ali", "password", "password123"));

        mockMvc.perform(get("/test/whoami").header("Authorization", bearer(body(result).get("accessToken").asString())))
                .andExpect(jsonPath("$.authorities").value(hasItem("ROLE_waiter")));
    }

    @Test
    void realToken_scopesApiCallsToItsOwnCompany() throws Exception {
        UUID companyA = createCompany("Company A", "a@example.com");
        UUID companyB = createCompany("Company B", "b@example.com");
        createUser(companyB, createRole(companyB, "waiter"), "veli");
        String tokenA = loginAsOwner(companyA);

        mockMvc.perform(get("/api/users").header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].companyUuid").value(companyA.toString()));
        mockMvc.perform(get("/api/companies/me").header("Authorization", bearer(tokenA)))
                .andExpect(jsonPath("$.uuid").value(companyA.toString()));
    }

    // ---------- Geçersiz tokenlar ----------

    @Test
    void protectedEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withTamperedSignature_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        String token = loginAsOwner(companyUuid);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        mockMvc.perform(get("/api/users").header("Authorization", bearer(tampered))).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withExpiredToken_returns401() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        Instant past = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(ownerUserOf(companyUuid).toString())
                .issuedAt(past.minusSeconds(60))
                .expiresAt(past)
                .claim("companyId", companyUuid.toString())
                .claim("role", "OWNER")
                .build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/users").header("Authorization", bearer(expired))).andExpect(status().isUnauthorized());
    }
}
