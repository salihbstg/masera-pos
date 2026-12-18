package com.maserapos.company.controller;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Şirket e-postası sahibin giriş bilgisidir: COMPANY_UPDATE izni onu değiştirmeye yetmez. */
class CompanyEmailProtectionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private TransactionTemplate transaction;

    private UUID company;
    private UUID admin;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        createCompany("Company B", "b@example.com");
        // Bütün izinlere sahip yönetici bile sahip değildir.
        UUID role = createRole(company, "admin");
        setRolePermissions(company, role,
                jdbc.queryForList("select code from permissions", String.class).toArray(String[]::new)).andExpect(status().isOk());
        admin = createUser(company, role, "admin");
    }

    private ResultActions update(RequestPostProcessor actor, String name, String email) throws Exception {
        return mockMvc.perform(put("/api/companies").contentType(MediaType.APPLICATION_JSON).with(actor)
                .content(json(map("companyName", name, "contactEmail", email))));
    }

    private ResultActions ownerLogin(String email) throws Exception {
        return mockMvc.perform(postJson("/api/auth/login", map("identifier", email, "password", "password123")));
    }

    private String emailInDatabase() {
        return jdbc.queryForObject("select contact_email from companies where uuid = ?", String.class, company);
    }

    @Test
    void nonOwner_cannotChangeEmail_evenWithAllPermissions() throws Exception {
        update(asUser(admin), "New Name", "attacker@example.com").andExpect(status().isForbidden());
        // Başka şirkette kayıtlı e-posta da aynı cevabı alır: kayıtlı olup olmadığı anlaşılmaz.
        update(asUser(admin), "New Name", "b@example.com").andExpect(status().isForbidden());

        assertThat(jdbc.queryForMap("select company_name, contact_email from companies where uuid = ?", company))
                .isEqualTo(Map.of("company_name", "Company A", "contact_email", "a@example.com"));
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'COMPANY_UPDATED'", Long.class)).isZero();
        ownerLogin("a@example.com").andExpect(status().isOk());
    }

    @Test
    void nonOwner_canStillUpdateOtherFields() throws Exception {
        update(asUser(admin), "New Name", "A@Example.com").andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("New Name"))
                .andExpect(jsonPath("$.contactEmail").value("a@example.com"));
    }

    @Test
    void owner_canChangeEmail_withinExistingRules_andItIsAudited() throws Exception {
        update(asOwner(company), "Company A", "not-an-email").andExpect(status().isBadRequest());
        update(asOwner(company), "Company A", "b@example.com").andExpect(status().isConflict());
        assertThat(emailInDatabase()).isEqualTo("a@example.com");

        update(asOwner(company), "Company A", "New@Example.com").andExpect(status().isOk());

        ownerLogin("new@example.com").andExpect(status().isOk());
        ownerLogin("a@example.com").andExpect(status().isUnauthorized());
        ownerLogin("b@example.com").andExpect(status().isOk());
        Map<String, Object> log = jdbc.queryForMap(
                "select actor_user_id, company_id, details from audit_logs where action = 'COMPANY_UPDATED'");
        assertThat(log.get("actor_user_id")).isEqualTo(ownerUserOf(company));
        assertThat(log.get("company_id")).isEqualTo(company);
        assertThat((String) log.get("details")).contains("contactEmail").doesNotContain("example.com");
    }

    @Test
    void concurrentNameUpdate_doesNotRestoreOldEmail() throws Exception {
        try (var otherRequest = Executors.newSingleThreadExecutor()) {
            transaction.executeWithoutResult(tx -> {
                Company staleCopy = companyRepository.findById(company).orElseThrow();
                try {
                    otherRequest.submit(() -> update(asOwner(company), "Company A", "new@example.com").andExpect(status().isOk())).get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                staleCopy.setCompanyName("New Name");
            });
        }

        assertThat(emailInDatabase()).isEqualTo("new@example.com");
    }
}
