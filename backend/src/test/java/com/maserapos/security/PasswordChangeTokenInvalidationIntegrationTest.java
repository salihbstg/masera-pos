package com.maserapos.security;

import com.maserapos.support.AbstractIntegrationTest;
import com.maserapos.user.entity.User;
import com.maserapos.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Gerçek giriş ve gerçek JWT ile: şifre değişince eski token'lar reddedilir. */
class PasswordChangeTokenInvalidationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TransactionTemplate transaction;

    private UUID company;
    private UUID role;
    private UUID ali;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        role = createRole(company, "manager");
        setRolePermissions(company, role, "USER_READ", "USER_UPDATE", "COMPANY_ACTIVATE").andExpect(status().isOk());
        ali = createUser(company, role, "ali");
    }

    private ResultActions tryLogin(String username, String password) throws Exception {
        UUID portal = jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, company);
        return mockMvc.perform(postJson("/api/auth/login",
                map("portalAddress", portal, "identifier", username, "password", password)));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = tryLogin(username, password).andExpect(status().isOk()).andReturn();
        return "Bearer " + body(result).get("accessToken").asString();
    }

    private ResultActions listUsers(String token) throws Exception {
        return mockMvc.perform(get("/api/users").header("Authorization", token));
    }

    private ResultActions update(String token, UUID user, String username, String password) throws Exception {
        return mockMvc.perform(put("/api/users/{uuid}", user).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(map("username", username, "roleUuid", role, "password", password))));
    }

    private int versionOf(UUID user) {
        return jdbc.queryForObject("select token_version from users where uuid = ?", Integer.class, user);
    }

    @Test
    void ownPasswordChange_invalidatesAllOldTokens_andNewLoginWorks() throws Exception {
        String firstDevice = login("ali", "password123");
        String secondDevice = login("ali", "password123");
        listUsers(firstDevice).andExpect(status().isOk());

        mockMvc.perform(put("/api/auth/password").header("Authorization", firstDevice).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("currentPassword", "password123", "newPassword", "newPassword1")))).andExpect(status().isNoContent());

        for (String old : List.of(firstDevice, secondDevice)) {
            listUsers(old).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.message").value("Kimlik doğrulaması geçersiz."));
        }
        tryLogin("ali", "password123").andExpect(status().isUnauthorized());
        listUsers(login("ali", "newPassword1")).andExpect(status().isOk());
    }

    @Test
    void passwordChangeByManager_invalidatesOnlyThatUser() throws Exception {
        createUser(company, role, "veli");
        UUID otherCompany = createCompany("Company B", "b@example.com");
        String aliToken = login("ali", "password123");
        String veliToken = login("veli", "password123");
        String ownerToken = login("owner", "password123");
        String otherCompanyToken = "Bearer " + body(mockMvc.perform(postJson("/api/auth/login",
                map("identifier", "b@example.com", "password", "password123"))).andReturn()).get("accessToken").asString();

        update(ownerToken, ali, "ali", "newPassword1").andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenVersion").doesNotExist());

        listUsers(aliToken).andExpect(status().isUnauthorized());
        listUsers(veliToken).andExpect(status().isOk());
        listUsers(ownerToken).andExpect(status().isOk());
        listUsers(otherCompanyToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].companyUuid").value(otherCompany.toString()));
    }

    @Test
    void updateWithoutPassword_orRejectedPasswordChange_keepsTokenValid() throws Exception {
        createUser(company, role, "veli");
        String token = login("ali", "password123");

        update(token, ali, "ali2", null).andExpect(status().isOk());
        String ownerToken = login("owner", "password123");
        update(ownerToken, ali, "ali2", "short").andExpect(status().isBadRequest());
        update(ownerToken, ali, "veli", "newPassword1").andExpect(status().isConflict());

        assertThat(versionOf(ali)).isZero();
        listUsers(token).andExpect(status().isOk());
        tryLogin("ali2", "password123").andExpect(status().isOk());
    }

    @Test
    void deactivationChecks_stillWorkAfterPasswordChange() throws Exception {
        String oldToken = login("ali", "password123");
        String ownerToken = login("owner", "password123");
        update(ownerToken, ali, "ali", "newPassword1").andExpect(status().isOk());
        String newToken = login("ali", "newPassword1");

        mockMvc.perform(delete("/api/users/{uuid}", ali).header("Authorization", ownerToken)).andExpect(status().isNoContent());
        listUsers(newToken).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/users/{uuid}/activate", ali).header("Authorization", ownerToken)).andExpect(status().isOk());
        listUsers(newToken).andExpect(status().isOk());
        // Yeniden aktifleştirme, şifre değişikliğinden önceki token'ı canlandırmaz.
        listUsers(oldToken).andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/companies").header("Authorization", ownerToken)).andExpect(status().isNoContent());
        listUsers(newToken).andExpect(status().isUnauthorized());
        // Pasif şirketi aktifleştirme istisnası eski token'a kapı açmaz, güncel token'la çalışır.
        mockMvc.perform(patch("/api/companies/activate").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/companies/activate").header("Authorization", newToken)).andExpect(status().isOk());
    }

    @Test
    void signedTokenWithoutTokenVersionClaim_isRejected() throws Exception {
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(ali.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900))
                .claim("companyId", company.toString()).claim("role", "manager").build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        listUsers("Bearer " + token).andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentUpdateOfAnotherField_doesNotRestoreOldPasswordOrTokens() throws Exception {
        String oldToken = login("ali", "password123");
        String ownerToken = login("owner", "password123");
        try (var otherRequest = Executors.newSingleThreadExecutor()) {
            transaction.executeWithoutResult(tx -> {
                User staleCopy = userRepository.findById(ali).orElseThrow();
                try {
                    otherRequest.submit(() -> update(ownerToken, ali, "ali", "newPassword1").andExpect(status().isOk())).get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                staleCopy.setUsername("ali2");
            });
        }

        assertThat(versionOf(ali)).isEqualTo(1);
        listUsers(oldToken).andExpect(status().isUnauthorized());
        tryLogin("ali2", "password123").andExpect(status().isUnauthorized());
        tryLogin("ali2", "newPassword1").andExpect(status().isOk());
    }

    @Test
    void parallelPasswordChanges_eachProduceANewVersion() throws Exception {
        String ownerToken = login("owner", "password123");
        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Future<ResultActions>> results = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                String password = "newPassword" + i;
                results.add(pool.submit(() -> update(ownerToken, ali, "ali", password)));
            }
            for (Future<ResultActions> result : results) {
                result.get().andExpect(status().isOk());
            }
        }
        assertThat(versionOf(ali)).isEqualTo(4);
    }
}
