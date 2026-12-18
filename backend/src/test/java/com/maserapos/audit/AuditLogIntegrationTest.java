package com.maserapos.audit;

import com.maserapos.audit.service.AuditLogService;
import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.IllegalTransactionStateException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuditLogIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private AuditLogService auditLogService;

    private UUID company;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
    }

    private List<String> actionsOn(UUID entity) {
        return jdbc.queryForList("select action from audit_logs where entity_id = ? order by created_at, action", String.class, entity);
    }

    @Test
    void criticalOperations_areRecordedWithActorAndCompany() throws Exception {
        UUID role = createRole(company, "waiter");
        UUID otherRole = createRole(company, "cashier");
        UUID user = createUser(company, role, "ali");
        setRolePermissions(company, role, "USER_READ").andExpect(status().isOk());
        setUserPermissions(company, user, List.of(), List.of("USER_READ")).andExpect(status().isOk());
        mockMvc.perform(put("/api/users/{uuid}", user).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("username", "ali", "roleUuid", otherRole))).with(asOwner(company))).andExpect(status().isOk());
        mockMvc.perform(delete("/api/users/{uuid}", user).with(asOwner(company))).andExpect(status().isNoContent());
        mockMvc.perform(patch("/api/users/{uuid}/activate", user).with(asOwner(company))).andExpect(status().isOk());
        mockMvc.perform(delete("/api/roles/{uuid}", role).with(asOwner(company))).andExpect(status().isNoContent());
        mockMvc.perform(put("/api/companies").contentType(MediaType.APPLICATION_JSON)
                .content(json(map("companyName", "New Name", "contactEmail", "a@example.com"))).with(asOwner(company))).andExpect(status().isOk());
        mockMvc.perform(delete("/api/companies").with(asOwner(company))).andExpect(status().isNoContent());
        mockMvc.perform(patch("/api/companies/activate").with(asOwner(company))).andExpect(status().isOk());

        assertThat(actionsOn(user)).containsExactly("USER_CREATED", "USER_PERMISSIONS_CHANGED", "USER_ROLE_CHANGED",
                "USER_DEACTIVATED", "USER_ACTIVATED");
        assertThat(actionsOn(role)).containsExactly("ROLE_CREATED", "ROLE_PERMISSIONS_CHANGED", "ROLE_DELETED");
        assertThat(actionsOn(company)).containsExactly("COMPANY_UPDATED", "COMPANY_DEACTIVATED", "COMPANY_ACTIVATED");
        assertThat(jdbc.queryForList("select distinct actor_user_id from audit_logs where entity_id in (?, ?, ?)",
                UUID.class, user, role, company)).containsExactly(ownerUserOf(company));
        assertThat(jdbc.queryForList("select distinct company_id from audit_logs", UUID.class)).containsExactly(company);
    }

    @Test
    void failedOrIneffectiveOperation_createsNoRecord() throws Exception {
        UUID role = createRole(company, "waiter");
        createUser(company, role, "ali");
        long before = jdbc.queryForObject("select count(*) from audit_logs", Long.class);

        mockMvc.perform(postJsonAs(company, "/api/users", map("username", "ALI", "password", "password123", "roleUuid", role)))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/roles/{uuid}", role).with(asOwner(company))).andExpect(status().isConflict());
        mockMvc.perform(patch("/api/companies/activate").with(asOwner(company))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from audit_logs", Long.class)).isEqualTo(before);
    }

    @Test
    void record_outsideTransaction_isRejected() {
        assertThatThrownBy(() -> auditLogService.record(company, null, AuditAction.ROLE_CREATED, AuditEntityType.ROLE,
                UUID.randomUUID(), Map.of())).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void sensitiveValues_areNeverWritten() throws Exception {
        UUID role = createRole(company, "waiter");
        UUID user = createUser(company, role, "ali");
        mockMvc.perform(put("/api/users/{uuid}", user).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("username", "secretname", "password", "brandNewPass1", "roleUuid", role))).with(asOwner(company))).andExpect(status().isOk());
        mockMvc.perform(put("/api/companies").contentType(MediaType.APPLICATION_JSON)
                .content(json(map("companyName", "Company A", "contactEmail", "private@example.com", "phone", "+905551234567")))
                .with(asOwner(company))).andExpect(status().isOk());

        String all = String.join("\n", jdbc.queryForList("select details from audit_logs where details is not null", String.class));
        assertThat(all).contains("passwordChanged", "contactEmail", "phone")
                .doesNotContain("brandNewPass1", "password123", "$2", "private@example.com", "+905551234567", "secretname");
    }

    @Test
    void auditLogs_areListedOnlyForOwnCompany() throws Exception {
        UUID other = createCompany("Company B", "b@example.com");
        UUID otherRole = createRole(other, "secret-role");
        UUID ownRole = createRole(company, "waiter");

        String body = mockMvc.perform(get("/api/audit-logs").param("size", "100").with(asOwner(company)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(body).contains(ownRole.toString()).doesNotContain(otherRole.toString(), "secret-role");
        mockMvc.perform(get("/api/audit-logs").param("sort", "details").with(asOwner(company))).andExpect(status().isBadRequest());
    }

    @Test
    void records_cannotBeUpdatedOrDeleted_evenWithSql() {
        assertThatThrownBy(() -> jdbc.update("update audit_logs set action = 'X'")).hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.update("delete from audit_logs")).hasMessageContaining("silinemez");
    }
}
