package com.maserapos.security;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** USER_UPDATE izni, kendisinden yetkili birinin şifresini belirleyip hesabını ele geçirmeye yetmemelidir. */
class PasswordTakeoverProtectionIntegrationTest extends AbstractIntegrationTest {

    private UUID company;
    private UUID supervisorRole;
    private UUID managerRole;
    private UUID waiterRole;
    private UUID supervisor;
    private UUID manager;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        supervisorRole = createRole(company, "supervisor");
        managerRole = createRole(company, "manager");
        waiterRole = createRole(company, "waiter");
        setRolePermissions(company, supervisorRole, "USER_READ", "USER_UPDATE").andExpect(status().isOk());
        setRolePermissions(company, managerRole, "USER_READ", "USER_UPDATE", "AUDIT_READ").andExpect(status().isOk());
        setRolePermissions(company, waiterRole, "USER_READ").andExpect(status().isOk());
        supervisor = createUser(company, supervisorRole, "supervisor");
        manager = createUser(company, managerRole, "manager");
    }

    private ResultActions update(RequestPostProcessor actor, UUID user, String username, UUID role, String password) throws Exception {
        return mockMvc.perform(put("/api/users/{uuid}", user).contentType(MediaType.APPLICATION_JSON).with(actor)
                .content(json(map("username", username, "roleUuid", role, "password", password))));
    }

    private ResultActions login(String username, String password) throws Exception {
        UUID portal = jdbc.queryForObject("select portal_address from companies where uuid = ?", UUID.class, company);
        return mockMvc.perform(postJson("/api/auth/login",
                map("portalAddress", portal, "identifier", username, "password", password)));
    }

    private Object rowOf(UUID user) {
        return jdbc.queryForMap("select username, password, role_id, token_version from users where uuid = ?", user);
    }

    @Test
    void passwordOfMorePrivilegedUser_cannotBeSet_andNothingChanges() throws Exception {
        Object before = rowOf(manager);

        update(asUser(supervisor), manager, "renamed", managerRole, "hijacked123").andExpect(status().isForbidden());

        assertThat(rowOf(manager)).isEqualTo(before);
        login("manager", "hijacked123").andExpect(status().isUnauthorized());
        login("manager", "password123").andExpect(status().isOk());
    }

    @Test
    void demotingInTheSameRequest_doesNotBypassTheCheck() throws Exception {
        Object before = rowOf(manager);

        update(asUser(supervisor), manager, "manager", waiterRole, "hijacked123").andExpect(status().isForbidden());

        assertThat(rowOf(manager)).isEqualTo(before);
    }

    @Test
    void personalGrantsAndDenies_areTakenIntoAccount() throws Exception {
        UUID waiter = createUser(company, waiterRole, "waiter");
        setUserPermissions(company, waiter, List.of("ROLE_READ"), List.of()).andExpect(status().isOk());
        update(asUser(supervisor), waiter, "waiter", waiterRole, "newPassword1").andExpect(status().isForbidden());

        // Fazla izin kişisel yasakla kaldırılınca hedef artık daha yetkili değildir.
        setUserPermissions(company, manager, List.of(), List.of("AUDIT_READ")).andExpect(status().isOk());
        update(asUser(supervisor), manager, "manager", managerRole, "newPassword1").andExpect(status().isOk());

        // İşlemi yapanın kendi yasağı da hesaba katılır.
        UUID peer = createUser(company, supervisorRole, "peer");
        setUserPermissions(company, supervisor, List.of(), List.of("USER_READ")).andExpect(status().isOk());
        update(asUser(supervisor), peer, "peer", supervisorRole, "newPassword1").andExpect(status().isForbidden());
    }

    @Test
    void allowedResets_stillWork() throws Exception {
        UUID waiter = createUser(company, waiterRole, "waiter");
        UUID peer = createUser(company, supervisorRole, "peer");

        update(asUser(supervisor), waiter, "waiter", waiterRole, "newPassword1").andExpect(status().isOk());
        update(asUser(supervisor), peer, "peer", supervisorRole, "newPassword1").andExpect(status().isOk());
        update(asUser(manager), supervisor, "supervisor", supervisorRole, "newPassword1").andExpect(status().isOk());
        update(asOwner(company), manager, "manager", managerRole, "newPassword1").andExpect(status().isOk());

        for (String username : List.of("waiter", "peer", "supervisor", "manager")) {
            login(username, "newPassword1").andExpect(status().isOk());
        }
    }

    @Test
    void updateWithoutPassword_ofMorePrivilegedUser_isRejectedToo() throws Exception {
        update(asUser(supervisor), manager, "manager2", managerRole, null).andExpect(status().isForbidden());
    }
}
