package com.maserapos.audit;

import com.maserapos.audit.repository.AuditLogRepository;
import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Audit yazımı başarısız olduğunda işlemin de geri alındığını gösterir (aynı transaction). */
class AuditFailureRollbackIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private AuditLogRepository auditLogRepository;

    private void failOn(AuditAction action) {
        when(auditLogRepository.save(argThat(log -> log != null && log.getAction() == action)))
                .thenThrow(new IllegalStateException("audit yazılamadı"));
    }

    @Test
    void roleIsNotCreated_whenAuditFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        failOn(AuditAction.ROLE_CREATED);

        mockMvc.perform(postJsonAs(company, "/api/roles", map("name", "waiter"))).andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForObject("select count(*) from roles where name = 'waiter'", Long.class)).isZero();
    }

    @Test
    void passwordAndTokenVersionAreRolledBack_andOldTokenStaysValid_whenPasswordChangeFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID role = createRole(company, "manager");
        setRolePermissions(company, role, "USER_READ", "USER_UPDATE").andExpect(status().isOk());
        UUID ali = createUser(company, role, "ali");
        Map<String, Object> before = jdbc.queryForMap("select password, token_version from users where uuid = ?", ali);
        Map<String, Object> credentials = map("identifier", "ali", "password", "password123",
                "portalAddress", jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, company));
        String token = "Bearer " + body(mockMvc.perform(postJson("/api/auth/login", credentials)).andReturn())
                .get("accessToken").asString();
        // Şifre ve sürüm yazıldıktan sonra, aynı transaction içindeki son adım başarısız olur.
        failOn(AuditAction.USER_UPDATED);

        mockMvc.perform(put("/api/users/{uuid}", ali).with(asOwner(company)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", role, "password", "newPassword1"))))
                .andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForMap("select password, token_version from users where uuid = ?", ali)).isEqualTo(before);
        mockMvc.perform(get("/api/users").header("Authorization", token)).andExpect(status().isOk());
        mockMvc.perform(postJson("/api/auth/login", credentials)).andExpect(status().isOk());
    }

    @Test
    void ownPasswordChangeIsRolledBack_whenAuditFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID owner = ownerUserOf(company);
        Map<String, Object> before = jdbc.queryForMap("select password, token_version from users where uuid = ?", owner);
        failOn(AuditAction.USER_UPDATED);

        mockMvc.perform(put("/api/auth/password").with(asOwner(company)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("currentPassword", "password123", "newPassword", "newPassword1"))))
                .andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForMap("select password, token_version from users where uuid = ?", owner)).isEqualTo(before);
    }

    @Test
    void companyEmailChangeIsRolledBack_whenAuditFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        failOn(AuditAction.COMPANY_UPDATED);

        mockMvc.perform(put("/api/companies").with(asOwner(company)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("companyName", "New Name", "contactEmail", "new@example.com"))))
                .andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForMap("select company_name, contact_email from companies where uuid = ?", company))
                .containsEntry("company_name", "Company A").containsEntry("contact_email", "a@example.com");
        mockMvc.perform(postJson("/api/auth/login", map("identifier", "a@example.com", "password", "password123")))
                .andExpect(status().isOk());
    }

    @Test
    void userDeactivationIsRolledBack_whenAuditFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID ali = createUser(company, createRole(company, "waiter"), "ali");
        failOn(AuditAction.USER_DEACTIVATED);

        mockMvc.perform(delete("/api/users/{uuid}", ali).with(asOwner(company))).andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForObject("select is_active from users where uuid = ?", Boolean.class, ali)).isTrue();
    }

    @Test
    void permissionReductionAndActivationAreRolledBack_whenAuditFails() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID role = createRole(company, "waiter");
        UUID ali = createUser(company, role, "ali");
        setRolePermissions(company, role, "USER_READ", "ROLE_READ").andExpect(status().isOk());
        jdbc.update("update users set is_active = false where uuid = ?", ali);
        failOn(AuditAction.ROLE_PERMISSIONS_CHANGED);
        failOn(AuditAction.USER_PERMISSIONS_CHANGED);
        failOn(AuditAction.USER_ACTIVATED);

        setRolePermissions(company, role, "USER_READ", "AUDIT_READ").andExpect(status().isInternalServerError());
        setUserPermissions(company, ali, List.of("AUDIT_READ"), List.of("USER_READ")).andExpect(status().isInternalServerError());
        mockMvc.perform(patch("/api/users/{uuid}/activate", ali).with(asOwner(company))).andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForList("select p.code from role_permissions rp join permissions p on p.uuid = rp.permission_id where rp.role_id = ?",
                String.class, role)).containsExactlyInAnyOrder("USER_READ", "ROLE_READ");
        assertThat(jdbc.queryForObject("select count(*) from user_permissions where user_id = ?", Long.class, ali)).isZero();
        assertThat(jdbc.queryForObject("select is_active from users where uuid = ?", Boolean.class, ali)).isFalse();
    }

    @Test
    void companyRoleAndPermissionsAreRolledBack_whenOwnerUserStepFails() throws Exception {
        failOn(AuditAction.USER_CREATED);

        mockMvc.perform(postJson("/api/companies", map("companyName", "Company A", "contactEmail", "a@example.com",
                "password", "password123"))).andExpect(status().isInternalServerError());

        for (String table : new String[]{"companies", "roles", "users", "role_permissions"}) {
            assertThat(jdbc.queryForObject("select count(*) from " + table, Long.class)).as(table).isZero();
        }
    }
}
