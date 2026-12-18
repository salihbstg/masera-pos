package com.maserapos.security;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Güncelleme, rol değiştirme ve pasifleştirme: hedefin etkin izinleri işlemi yapanınkini aşamaz. */
class UserManagementBoundaryIntegrationTest extends AbstractIntegrationTest {

    private UUID company;
    private UUID waiterRole;
    private UUID managerRole;
    private UUID supervisor;
    private UUID manager;
    private UUID waiter;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        UUID supervisorRole = createRole(company, "supervisor");
        managerRole = createRole(company, "manager");
        waiterRole = createRole(company, "waiter");
        setRolePermissions(company, supervisorRole, "USER_READ", "USER_UPDATE", "USER_DEACTIVATE").andExpect(status().isOk());
        setRolePermissions(company, managerRole, "USER_READ", "USER_UPDATE", "USER_DEACTIVATE", "AUDIT_READ").andExpect(status().isOk());
        setRolePermissions(company, waiterRole, "USER_READ").andExpect(status().isOk());
        supervisor = createUser(company, supervisorRole, "supervisor");
        manager = createUser(company, managerRole, "manager");
        waiter = createUser(company, waiterRole, "waiter");
    }

    private ResultActions update(UUID actor, UUID user, String username, UUID role, String password) throws Exception {
        return mockMvc.perform(put("/api/users/{uuid}", user).contentType(MediaType.APPLICATION_JSON).with(asUser(actor))
                .content(json(map("username", username, "roleUuid", role, "password", password))));
    }

    private ResultActions deactivate(UUID actor, UUID user) throws Exception {
        return mockMvc.perform(delete("/api/users/{uuid}", user).with(asUser(actor)));
    }

    private Map<String, Object> rowOf(UUID user) {
        return jdbc.queryForMap("select username, password, role_id, is_active, token_version, updated_at from users where uuid = ?", user);
    }

    private long auditCount() {
        return jdbc.queryForObject("select count(*) from audit_logs", Long.class);
    }

    @Test
    void morePrivilegedUser_cannotBeRenamedDemotedOrDeactivated() throws Exception {
        Map<String, Object> before = rowOf(manager);
        long auditBefore = auditCount();

        update(supervisor, manager, "renamed", managerRole, null).andExpect(status().isForbidden());
        update(supervisor, manager, "manager", waiterRole, null).andExpect(status().isForbidden());
        deactivate(supervisor, manager).andExpect(status().isForbidden());

        assertThat(rowOf(manager)).isEqualTo(before);
        assertThat(auditCount()).isEqualTo(auditBefore);
    }

    @Test
    void lessOrEquallyPrivilegedUser_canBeManaged() throws Exception {
        update(supervisor, waiter, "waiter2", waiterRole, "newPassword1").andExpect(status().isOk());
        deactivate(supervisor, waiter).andExpect(status().isNoContent());

        update(manager, supervisor, "supervisor2", waiterRole, null).andExpect(status().isOk());
        deactivate(manager, supervisor).andExpect(status().isNoContent());
    }

    @Test
    void personalGrantsAndDenies_areTakenIntoAccount() throws Exception {
        setUserPermissions(company, waiter, List.of("ROLE_READ"), List.of()).andExpect(status().isOk());
        update(supervisor, waiter, "waiter2", waiterRole, null).andExpect(status().isForbidden());
        deactivate(supervisor, waiter).andExpect(status().isForbidden());

        // DENY hedefin fazla iznini kaldırınca hedef artık daha yetkili değildir.
        setUserPermissions(company, manager, List.of(), List.of("AUDIT_READ")).andExpect(status().isOk());
        update(supervisor, manager, "manager2", managerRole, null).andExpect(status().isOk());
        deactivate(supervisor, manager).andExpect(status().isNoContent());
    }

    @Test
    void denyOfActor_isTakenIntoAccount() throws Exception {
        setUserPermissions(company, supervisor, List.of(), List.of("USER_READ")).andExpect(status().isOk());

        update(supervisor, waiter, "waiter2", waiterRole, null).andExpect(status().isForbidden());
        deactivate(supervisor, waiter).andExpect(status().isForbidden());
    }

    @Test
    void ownPassword_cannotBeChangedThroughUserUpdate_butOwnUsernameCan() throws Exception {
        Map<String, Object> before = rowOf(supervisor);
        UUID ownRole = (UUID) before.get("role_id");

        update(supervisor, supervisor, "supervisor", ownRole, "newPassword1").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Kendi şifrenizi bu işlemle değiştiremezsiniz; şifre değiştirme işlemini kullanın."));
        assertThat(rowOf(supervisor)).isEqualTo(before);

        update(supervisor, supervisor, "supervisor2", ownRole, null).andExpect(status().isOk());
        assertThat(rowOf(supervisor).get("password")).isEqualTo(before.get("password"));
    }

    @Test
    void ownerAndUsersOfOtherCompany_stayProtected() throws Exception {
        UUID other = createCompany("Company B", "b@example.com");
        UUID otherRole = createRole(other, "waiter");
        UUID otherUser = createUser(other, otherRole, "veli");
        Map<String, Object> ownerBefore = rowOf(ownerUserOf(company));
        Map<String, Object> otherBefore = rowOf(otherUser);

        update(supervisor, ownerUserOf(company), "owner", waiterRole, null).andExpect(status().isConflict());
        deactivate(supervisor, ownerUserOf(company)).andExpect(status().isConflict());
        for (UUID actor : List.of(supervisor, ownerUserOf(company))) {
            update(actor, otherUser, "hacked", otherRole, "newPassword1").andExpect(status().isNotFound());
            deactivate(actor, otherUser).andExpect(status().isNotFound());
        }

        assertThat(rowOf(ownerUserOf(company))).isEqualTo(ownerBefore);
        assertThat(rowOf(otherUser)).isEqualTo(otherBefore);
    }
}
