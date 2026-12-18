package com.maserapos.security.ratelimit;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Varsayılan sınırlarla: hesap+IP 5 / 5 dk, IP 30 / 5 dk, hesap 30 / 15 dk. */
class LoginRateLimitIntegrationTest extends AbstractIntegrationTest {

    private UUID portal;

    @BeforeEach
    void setUp() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID role = createRole(company, "waiter");
        createUser(company, role, "isik");
        createUser(company, role, "veli");
        portal = jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, company);
    }

    private ResultActions login(String ip, Map<String, Object> body) throws Exception {
        return mockMvc.perform(postJson("/api/auth/login", body).with(request -> {
            request.setRemoteAddr(ip);
            return request;
        }));
    }

    private Map<String, Object> staff(String username, String password) {
        return map("portalAddress", portal, "identifier", username, "password", password);
    }

    private Map<String, Object> owner(String email, String password) {
        return map("identifier", email, "password", password);
    }

    @Test
    void staffLogin_afterFiveFailures_returns429WithStandardBodyAndRetryAfter() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("1.1.1.1", staff("isik", "wrong-password")).andExpect(status().isUnauthorized());
        }
        var response = login("1.1.1.1", staff("isik", "password123"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("Too Many Requests"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn().getResponse();
        assertThat(Long.parseLong(response.getHeader("Retry-After"))).isBetween(1L, 300L);

        login("1.1.1.1", staff("veli", "password123")).andExpect(status().isOk());
        login("2.2.2.2", staff("isik", "password123")).andExpect(status().isOk());
    }

    @Test
    void ownerLogin_isLimitedAcrossSpellingAndLoginPath() throws Exception {
        login("1.1.1.1", owner("a@example.com", "wrong-password")).andExpect(status().isUnauthorized());
        login("1.1.1.1", owner("A@EXAMPLE.COM", "wrong-password")).andExpect(status().isUnauthorized());
        login("1.1.1.1", owner(" a@example.com ", "wrong-password")).andExpect(status().isUnauthorized());
        login("1.1.1.1", staff("owner", "wrong-password")).andExpect(status().isUnauthorized());
        login("1.1.1.1", staff("OWNER", "wrong-password")).andExpect(status().isUnauthorized());

        login("1.1.1.1", owner("a@example.com", "password123")).andExpect(status().isTooManyRequests());
        login("1.1.1.1", staff("owner", "password123")).andExpect(status().isTooManyRequests());
    }

    @Test
    void unknownAccount_isLimitedExactlyLikeExistingOne() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("1.1.1.1", staff("nobody", "wrong-password")).andExpect(status().isUnauthorized());
        }
        login("1.1.1.1", staff("nobody", "wrong-password")).andExpect(status().isTooManyRequests());
    }

    @Test
    void successfulLogin_resetsFailureCount() throws Exception {
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                login("1.1.1.1", staff("isik", "wrong-password")).andExpect(status().isUnauthorized());
            }
            login("1.1.1.1", staff("isik", "password123")).andExpect(status().isOk());
        }
    }

    @Test
    void changingIdentifiers_doesNotBypassIpLimit() throws Exception {
        for (int i = 0; i < 30; i++) {
            login("1.1.1.1", staff("guess" + i, "password123")).andExpect(status().isUnauthorized());
        }
        login("1.1.1.1", staff("veli", "password123")).andExpect(status().isTooManyRequests());
        login("2.2.2.2", staff("veli", "password123")).andExpect(status().isOk());
    }

    @Test
    void manySuccessfulLoginsFromOneNetwork_areNotLimited() throws Exception {
        for (int i = 0; i < 35; i++) {
            login("1.1.1.1", staff("veli", "password123")).andExpect(status().isOk());
        }
    }
}
