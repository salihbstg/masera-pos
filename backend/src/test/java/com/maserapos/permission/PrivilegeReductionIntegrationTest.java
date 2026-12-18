package com.maserapos.permission;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kendisinden yetkili birinin yetkisi azaltılamaz ve hesabı aktifleştirilemez (önce zayıflat, sonra yönet saldırısı). */
class PrivilegeReductionIntegrationTest extends AbstractIntegrationTest {

    private static final String[] SUPERVISOR = {"USER_READ", "USER_UPDATE", "USER_DEACTIVATE", "USER_ACTIVATE",
            "USER_PERMISSION_MANAGE", "ROLE_READ", "ROLE_PERMISSION_MANAGE"};
    private static final String[] MANAGER = {"USER_READ", "ROLE_READ", "AUDIT_READ"};

    private UUID company;
    private UUID supervisor;
    private UUID managerRole;
    private UUID manager;
    private UUID waiterRole;
    private UUID waiter;

    @BeforeEach
    void setUp() throws Exception {
        company = createCompany("Company A", "a@example.com");
        UUID supervisorRole = createRole(company, "supervisor");
        managerRole = createRole(company, "manager");
        waiterRole = createRole(company, "waiter");
        setRolePermissions(company, supervisorRole, SUPERVISOR).andExpect(status().isOk());
        setRolePermissions(company, managerRole, MANAGER).andExpect(status().isOk());
        setRolePermissions(company, waiterRole, "USER_READ", "ROLE_READ").andExpect(status().isOk());
        supervisor = createUser(company, supervisorRole, "supervisor");
        manager = createUser(company, managerRole, "manager");
        waiter = createUser(company, waiterRole, "waiter");
    }

    private ResultActions setUser(UUID actor, UUID user, List<String> grants, List<String> denies) throws Exception {
        return mockMvc.perform(put("/api/users/{uuid}/permissions", user).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("grants", grants, "denies", denies))).with(asUser(actor)));
    }

    private ResultActions setRole(UUID actor, UUID role, String... codes) throws Exception {
        return mockMvc.perform(put("/api/roles/{uuid}/permissions", role).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("permissions", codes))).with(asUser(actor)));
    }

    private ResultActions activate(UUID actor, UUID user) throws Exception {
        return mockMvc.perform(patch("/api/users/{uuid}/activate", user).with(asUser(actor)));
    }

    /** İzin, kullanıcı ve audit tablolarının tamamı: reddedilen istek hiçbir iz bırakmamalıdır. */
    private List<Object> snapshot() {
        return List.of(
                jdbc.queryForList("select * from role_permissions order by role_id, permission_id"),
                jdbc.queryForList("select * from user_permissions order by user_id, permission_id"),
                jdbc.queryForList("select uuid, username, password, role_id, is_active, token_version, updated_at from users order by uuid"),
                jdbc.queryForObject("select count(*) from audit_logs", Long.class));
    }

    // ---------- Kişisel izinler ----------

    @Test
    void denyOnMorePrivilegedUser_isRejected() throws Exception {
        List<Object> before = snapshot();

        setUser(supervisor, manager, List.of(), List.of("AUDIT_READ")).andExpect(status().isForbidden());
        // İşlemi yapanın kendisinde olan bir izni reddetmek de hedefin yetkisini azaltır.
        setUser(supervisor, manager, List.of(), List.of("USER_READ")).andExpect(status().isForbidden());
        // İzin verilebilecek bir ekleme, aynı istekteki reddi geçerli kılmaz; istek bütün olarak reddedilir.
        setUser(supervisor, manager, List.of("USER_UPDATE"), List.of("AUDIT_READ")).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void removingGrantOfMorePrivilegedUser_isRejected() throws Exception {
        setUserPermissions(company, waiter, List.of("AUDIT_READ", "USER_UPDATE"), List.of()).andExpect(status().isOk());
        List<Object> before = snapshot();

        setUser(supervisor, waiter, List.of(), List.of()).andExpect(status().isForbidden());
        setUser(supervisor, waiter, List.of("AUDIT_READ"), List.of()).andExpect(status().isForbidden());
        setUser(supervisor, waiter, List.of("USER_UPDATE"), List.of("AUDIT_READ")).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
    }

    // ---------- Rol izinleri ----------

    @Test
    void removingPermissionFromRoleOfMorePrivilegedUser_isRejected() throws Exception {
        List<Object> before = snapshot();

        setRole(supervisor, managerRole, "USER_READ", "ROLE_READ").andExpect(status().isForbidden());
        setRole(supervisor, managerRole, "AUDIT_READ", "ROLE_READ").andExpect(status().isForbidden());
        setRole(supervisor, managerRole).andExpect(status().isForbidden());
        // Ekleme ve kaldırma aynı istekte: ekleme de uygulanmaz.
        setRole(supervisor, managerRole, "USER_READ", "ROLE_READ", "USER_UPDATE").andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void oneMorePrivilegedUserInRole_evenInactive_blocksRemoval() throws Exception {
        UUID senior = createUser(company, waiterRole, "senior");
        setUserPermissions(company, senior, List.of("AUDIT_READ"), List.of()).andExpect(status().isOk());
        jdbc.update("update users set is_active = false where uuid = ?", senior);
        List<Object> before = snapshot();

        setRole(supervisor, waiterRole, "USER_READ").andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void roleChangeThatDoesNotReduceMorePrivilegedUser_isAllowed() throws Exception {
        UUID senior = createUser(company, waiterRole, "senior");
        // ROLE_READ kişisel olarak da verilmiş: rolden kaldırılması bu kullanıcının etkin iznini değiştirmez.
        setUserPermissions(company, senior, List.of("AUDIT_READ", "ROLE_READ"), List.of()).andExpect(status().isOk());

        setRole(supervisor, waiterRole, "USER_READ").andExpect(status().isOk());

        // Kişisel izin de kaldırılarak aynı sonuca iki adımda ulaşılamaz.
        setUser(supervisor, senior, List.of("AUDIT_READ"), List.of()).andExpect(status().isForbidden());
        // USER_READ ise yalnızca rolden gelir.
        setRole(supervisor, waiterRole).andExpect(status().isForbidden());
    }

    @Test
    void denyOfRoleUser_isTakenIntoAccount() throws Exception {
        // AUDIT_READ reddedilince yönetici artık daha yetkili değildir.
        setUserPermissions(company, manager, List.of(), List.of("AUDIT_READ")).andExpect(status().isOk());

        setRole(supervisor, managerRole, "AUDIT_READ", "ROLE_READ").andExpect(status().isOk());
    }

    // ---------- Aktifleştirme ----------

    @Test
    void morePrivilegedInactiveUser_cannotBeActivated() throws Exception {
        jdbc.update("update users set is_active = false where uuid in (?, ?)", manager, waiter);
        setUserPermissions(company, waiter, List.of("AUDIT_READ"), List.of()).andExpect(status().isOk());
        List<Object> before = snapshot();

        activate(supervisor, manager).andExpect(status().isForbidden());
        activate(supervisor, waiter).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
        mockMvc.perform(patch("/api/users/{uuid}/activate", manager).with(asOwner(company))).andExpect(status().isOk());
    }

    // ---------- Mevcut kurallar ----------

    @Test
    void lessOrEquallyPrivilegedUsers_canStillBeManaged() throws Exception {
        UUID peerRole = createRole(company, "peer");
        setRolePermissions(company, peerRole, SUPERVISOR).andExpect(status().isOk());
        UUID peer = createUser(company, peerRole, "peer");

        setUser(supervisor, peer, List.of(), List.of("USER_UPDATE")).andExpect(status().isOk());
        setRole(supervisor, peerRole, "USER_READ").andExpect(status().isOk());

        setUser(supervisor, waiter, List.of("USER_UPDATE"), List.of("ROLE_READ")).andExpect(status().isOk());
        setUser(supervisor, waiter, List.of(), List.of()).andExpect(status().isOk());
        setRole(supervisor, waiterRole, "USER_READ", "USER_UPDATE").andExpect(status().isOk());

        jdbc.update("update users set is_active = false where uuid = ?", waiter);
        activate(supervisor, waiter).andExpect(status().isOk());
    }

    @Test
    void wideningMorePrivilegedUser_staysAllowedWithinExistingRules() throws Exception {
        setUser(supervisor, manager, List.of("USER_UPDATE"), List.of()).andExpect(status().isOk());
        setRole(supervisor, managerRole, "USER_READ", "ROLE_READ", "AUDIT_READ", "USER_UPDATE").andExpect(status().isOk());
        setUser(supervisor, manager, List.of("USER_UPDATE", "COMPANY_UPDATE"), List.of()).andExpect(status().isForbidden());
    }

    @Test
    void ownerProtection_andOwnersOwnAuthority_areUnchanged() throws Exception {
        UUID owner = ownerUserOf(company);
        List<Object> before = snapshot();
        setUser(supervisor, owner, List.of(), List.of("AUDIT_READ")).andExpect(status().isConflict());
        setRole(supervisor, ownerRoleOf(company), "USER_READ").andExpect(status().isConflict());
        assertThat(snapshot()).isEqualTo(before);

        setUser(owner, manager, List.of(), List.of("AUDIT_READ")).andExpect(status().isOk());
        setRole(owner, managerRole, "USER_READ").andExpect(status().isOk());
    }
}
