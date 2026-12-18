package com.maserapos.security;

import com.maserapos.role.exception.OwnerProtectedException;
import com.maserapos.support.AbstractIntegrationTest;
import com.maserapos.user.dto.CreateUserRequest;
import com.maserapos.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Her senaryo hem sahibin kendisiyle hem de bütün izinlere sahip başka bir yöneticiyle denenir. */
class OwnerProtectionIntegrationTest extends AbstractIntegrationTest {

    private static final String ACCOUNT_MESSAGE = "Şirket sahibinin hesabı bu işlemle değiştirilemez.";
    private static final String ROLE_MESSAGE = "OWNER rolü korunur; oluşturulamaz, değiştirilemez veya silinemez.";

    @Autowired
    private UserService userService;

    private UUID company;
    private UUID owner;
    private UUID ownerRole;
    private UUID adminRole;
    private UUID admin;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        owner = ownerUserOf(company);
        ownerRole = ownerRoleOf(company);
        adminRole = createRole(company, "admin");
        setRolePermissions(company, adminRole,
                jdbc.queryForList("select code from permissions", String.class).toArray(String[]::new)).andExpect(status().isOk());
        admin = createUser(company, adminRole, "manager");
    }

    private ResultActions putAs(RequestPostProcessor actor, String url, UUID uuid, Object body) throws Exception {
        return mockMvc.perform(put(url, uuid).contentType(MediaType.APPLICATION_JSON).content(json(body)).with(actor));
    }

    private Map<String, Object> ownerRow() {
        return jdbc.queryForMap("select username, password, role_id, is_active, updated_at from users where uuid = ?", owner);
    }

    @Test
    void ownerAccount_cannotBeUpdatedByAnyone() throws Exception {
        Map<String, Object> before = ownerRow();
        for (RequestPostProcessor actor : List.of(asOwner(company), asUser(admin))) {
            for (Map<String, Object> body : List.of(
                    map("username", "owner", "roleUuid", adminRole),
                    map("username", "owner", "roleUuid", ownerRole, "password", "hijacked123"),
                    map("username", "renamed", "roleUuid", ownerRole))) {
                putAs(actor, "/api/users/{uuid}", owner, body)
                        .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(ACCOUNT_MESSAGE));
            }
        }
        assertThat(ownerRow()).isEqualTo(before);
    }

    @Test
    void ownerAccount_cannotBeDeactivatedByAnyone() throws Exception {
        for (RequestPostProcessor actor : List.of(asOwner(company), asUser(admin))) {
            mockMvc.perform(delete("/api/users/{uuid}", owner).with(actor))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(ACCOUNT_MESSAGE));
        }
        assertThat(ownerRow().get("is_active")).isEqualTo(true);
    }

    @Test
    void ownerPermissions_cannotBeReduced() throws Exception {
        for (RequestPostProcessor actor : List.of(asOwner(company), asUser(admin))) {
            putAs(actor, "/api/users/{uuid}/permissions", owner, map("grants", List.of(), "denies", List.of("USER_READ")))
                    .andExpect(status().isConflict());
            putAs(actor, "/api/roles/{uuid}/permissions", ownerRole, map("permissions", List.of("ROLE_PERMISSION_MANAGE")))
                    .andExpect(status().isConflict());
        }
        assertThat(jdbc.queryForObject("select count(*) from user_permissions where user_id = ?", Long.class, owner)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from role_permissions where role_id = ?", Long.class, ownerRole))
                .isEqualTo(jdbc.queryForObject("select count(*) from permissions", Long.class));
    }

    @Test
    void ownerRole_cannotBeRenamedOrDeleted() throws Exception {
        for (RequestPostProcessor actor : List.of(asOwner(company), asUser(admin))) {
            putAs(actor, "/api/roles/{uuid}", ownerRole, map("name", "patron"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(ROLE_MESSAGE));
            mockMvc.perform(delete("/api/roles/{uuid}", ownerRole).with(actor))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(ROLE_MESSAGE));
        }
        assertThat(ownerRoleOf(company)).isEqualTo(ownerRole);
    }

    @Test
    void secondOwner_cannotBeCreatedThroughAnyPath() throws Exception {
        for (RequestPostProcessor actor : List.of(asOwner(company), asUser(admin))) {
            putAs(actor, "/api/users/{uuid}", admin, map("username", "manager", "roleUuid", ownerRole)).andExpect(status().isBadRequest());
            MockHttpServletRequestBuilder create = postJson("/api/users",
                    map("username", "second", "password", "password123", "roleUuid", ownerRole));
            mockMvc.perform(create.with(actor)).andExpect(status().isBadRequest());
            for (String name : List.of("OWNER", "owner", "Owner")) {
                mockMvc.perform(postJson("/api/roles", map("name", name)).with(actor)).andExpect(status().isConflict());
                putAs(actor, "/api/roles/{uuid}", adminRole, map("name", name)).andExpect(status().isConflict());
            }
        }
        // Onboarding metodu doğrudan çağrılsa bile (controller atlanarak) ikinci sahip oluşmaz.
        assertThatThrownBy(() -> userService.createUserForCompany(company, null, new CreateUserRequest("second", "password123", ownerRole)))
                .isInstanceOf(OwnerProtectedException.class);
        assertThat(jdbc.queryForObject("select count(*) from users where role_id = ?", Long.class, ownerRole)).isEqualTo(1);
    }

    @Test
    void ownerLogin_andOrdinaryUserManagement_stillWork() throws Exception {
        mockMvc.perform(postJson("/api/auth/login", map("identifier", "a@example.com", "password", "password123")))
                .andExpect(status().isOk());
        putAs(asOwner(company), "/api/users/{uuid}", admin,
                map("username", "manager2", "roleUuid", adminRole, "password", "brandNewPass1")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/users/{uuid}", admin).with(asOwner(company))).andExpect(status().isNoContent());
    }
}
