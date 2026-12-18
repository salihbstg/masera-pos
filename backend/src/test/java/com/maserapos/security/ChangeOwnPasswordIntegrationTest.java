package com.maserapos.security;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PUT /api/auth/password: gerçek giriş ve gerçek JWT ile. */
class ChangeOwnPasswordIntegrationTest extends AbstractIntegrationTest {

    private UUID company;
    private UUID ali;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        ali = createUser(company, createRole(company, "waiter"), "ali");
    }

    private ResultActions tryLogin(String username, String password) throws Exception {
        UUID portal = jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, company);
        return mockMvc.perform(postJson("/api/auth/login",
                map("portalAddress", portal, "identifier", username, "password", password)));
    }

    private String login(String username, String password) throws Exception {
        return "Bearer " + body(tryLogin(username, password).andExpect(status().isOk()).andReturn()).get("accessToken").asString();
    }

    private ResultActions change(String token, Object body) throws Exception {
        return mockMvc.perform(put("/api/auth/password").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions change(String token, String current, String next) throws Exception {
        return change(token, map("currentPassword", current, "newPassword", next));
    }

    private Map<String, Object> rowOf(UUID user) {
        return jdbc.queryForMap("select username, password, role_id, is_active, token_version from users where uuid = ?", user);
    }

    @Test
    void owner_canChangeOwnPassword_oldTokenDiesAndEmailLoginUsesNewPassword() throws Exception {
        String oldToken = login("owner", "password123");
        String aliToken = login("ali", "password123");

        change(oldToken, "password123", "newPassword1").andExpect(status().isNoContent());

        mockMvc.perform(get("/api/companies/me").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
        tryLogin("owner", "password123").andExpect(status().isUnauthorized());
        mockMvc.perform(postJson("/api/auth/login", map("identifier", "a@example.com", "password", "newPassword1")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/companies/me").header("Authorization", login("owner", "newPassword1")))
                .andExpect(status().isOk());
        // Başka kullanıcının token'ı geçerlidir: 401 değil, izni olmadığı için 403 alır.
        mockMvc.perform(get("/api/users").header("Authorization", aliToken)).andExpect(status().isForbidden());
    }

    @Test
    void staffWithoutAnyPermission_canChangeOnlyOwnPassword() throws Exception {
        UUID owner = ownerUserOf(company);
        Map<String, Object> ownerBefore = rowOf(owner);

        // Gövdede başka bir kullanıcı gönderilse de yok sayılır.
        change(login("ali", "password123"), map("currentPassword", "password123", "newPassword", "newPassword1",
                "userUuid", owner, "uuid", owner)).andExpect(status().isNoContent());

        assertThat(rowOf(owner)).isEqualTo(ownerBefore);
        tryLogin("ali", "newPassword1").andExpect(status().isOk());
    }

    @Test
    void change_isAuditedWithoutPasswordValues() throws Exception {
        change(login("ali", "password123"), "password123", "newPassword1").andExpect(status().isNoContent());

        Map<String, Object> log = jdbc.queryForMap(
                "select actor_user_id, entity_id, details from audit_logs where action = 'USER_UPDATED'");
        assertThat(log.get("actor_user_id")).isEqualTo(ali);
        assertThat(log.get("entity_id")).isEqualTo(ali);
        assertThat((String) log.get("details")).contains("\"passwordChanged\":true")
                .doesNotContain("password123").doesNotContain("newPassword1");
    }

    @Test
    void wrongCurrentPassword_returns400AndKeepsPasswordAndSession() throws Exception {
        String token = login("ali", "password123");
        Map<String, Object> before = rowOf(ali);

        change(token, "wrong-password", "newPassword1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Mevcut şifre hatalı."));

        assertThat(rowOf(ali)).isEqualTo(before);
        mockMvc.perform(get("/api/users").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void guessingCurrentPassword_isRateLimitedTogetherWithLogin() throws Exception {
        String token = login("ali", "password123");
        for (int i = 0; i < 3; i++) {
            change(token, "wrong-password", "newPassword1").andExpect(status().isBadRequest());
        }
        for (int i = 0; i < 2; i++) {
            tryLogin("ali", "wrong-password").andExpect(status().isUnauthorized());
        }

        change(token, "password123", "newPassword1").andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        tryLogin("ali", "password123").andExpect(status().isTooManyRequests());
        // Diğer hesap aynı IP'den etkilenmez.
        change(login("owner", "password123"), "password123", "newPassword1").andExpect(status().isNoContent());
    }

    @Test
    void invalidNewPassword_returns400WithFieldError() throws Exception {
        String token = login("ali", "password123");
        Map<String, Object> before = rowOf(ali);

        for (String invalid : new String[]{"short", " ", "ş".repeat(40), "x".repeat(73)}) {
            change(token, "password123", invalid).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.validationErrors[0].field").value("newPassword"));
        }
        change(token, map("newPassword", "newPassword1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[0].field").value("currentPassword"));
        change(token, "ş".repeat(40), "newPassword1").andExpect(status().isBadRequest());

        assertThat(rowOf(ali)).isEqualTo(before);
    }

    @Test
    void missingOrStaleToken_andInactiveUserOrCompany_return401() throws Exception {
        mockMvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("currentPassword", "password123", "newPassword", "newPassword1"))))
                .andExpect(status().isUnauthorized());

        String stale = login("ali", "password123");
        change(stale, "password123", "newPassword1").andExpect(status().isNoContent());
        change(stale, "newPassword1", "newPassword2").andExpect(status().isUnauthorized());

        String token = login("ali", "newPassword1");
        jdbc.update("update users set is_active = false where uuid = ?", ali);
        change(token, "newPassword1", "newPassword2").andExpect(status().isUnauthorized());
        jdbc.update("update users set is_active = true where uuid = ?", ali);
        jdbc.update("update companies set is_active = false where uuid = ?", company);
        change(token, "newPassword1", "newPassword2").andExpect(status().isUnauthorized());
        jdbc.update("update companies set is_active = true where uuid = ?", company);

        tryLogin("ali", "newPassword1").andExpect(status().isOk());
    }
}
