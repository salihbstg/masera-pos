package com.maserapos.permission;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PermissionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    private UUID companyA;
    private UUID companyB;
    private UUID waiterRole;
    private UUID waiter;

    @BeforeEach
    void setUp() throws Exception {
        companyA = createCompany("Company A", "a@example.com");
        companyB = createCompany("Company B", "b@example.com");
        waiterRole = createRole(companyA, "waiter");
        waiter = createUser(companyA, waiterRole, "ali");
    }

    private void expectWaiterListUsers(int expectedStatus) throws Exception {
        mockMvc.perform(get("/api/users").with(asUser(waiter))).andExpect(status().is(expectedStatus));
    }

    // ---------- Katalog ve kapsam ----------

    @Test
    void catalogInDatabase_matchesPermissionCodeEnum() {
        assertThat(jdbc.queryForList("select code from permissions", String.class))
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(PermissionCode.values()).map(Enum::name).toList());
    }

    @Test
    void everyApiEndpoint_exceptLoginAndRegistration_declaresAPermission() {
        List<String> unprotected = handlerMapping.getHandlerMethods().values().stream()
                .filter(m -> m.getBeanType().getPackageName().startsWith("com.maserapos"))
                .filter(m -> m.getBeanType().getSimpleName().endsWith("Controller"))
                .filter(m -> !m.hasMethodAnnotation(PreAuthorize.class))
                .map(HandlerMethod::getShortLogMessage)
                .toList();

        assertThat(unprotected)
                .filteredOn(m -> m.contains("com.maserapos"))
                .allMatch(m -> m.contains("AuthenticationController#login") || m.contains("CompanyController#createCompany")
                        || m.contains("Test"));
        assertThat(unprotected).hasSizeGreaterThanOrEqualTo(2);
    }

    // ---------- 401 / 403 ----------

    @Test
    void userWithoutAnyPermission_gets403OnEveryProtectedEndpoint_andNothingChanges() throws Exception {
        Map<String, Object> user = map("username", "veli", "password", "password123", "roleUuid", waiterRole);
        Map<String, Object> company = map("companyName", "Hacked", "contactEmail", "x@example.com");
        Map<String, MockHttpServletRequestBuilder> requests = new LinkedHashMap<>();
        requests.put("company read", get("/api/companies/me"));
        requests.put("company update", put("/api/companies").contentType(MediaType.APPLICATION_JSON).content(json(company)));
        requests.put("company delete", delete("/api/companies"));
        requests.put("company activate", patch("/api/companies/activate"));
        requests.put("user create", postJson("/api/users", user));
        requests.put("user list", get("/api/users"));
        requests.put("user read", get("/api/users/{uuid}", waiter));
        requests.put("user update", put("/api/users/{uuid}", ownerUserOf(companyA)).contentType(MediaType.APPLICATION_JSON).content(json(user)));
        requests.put("user delete", delete("/api/users/{uuid}", ownerUserOf(companyA)));
        requests.put("user activate", patch("/api/users/{uuid}/activate", waiter));
        requests.put("role create", postJson("/api/roles", map("name", "cashier")));
        requests.put("role list", get("/api/roles"));
        requests.put("role read", get("/api/roles/{uuid}", waiterRole));
        requests.put("role update", put("/api/roles/{uuid}", waiterRole).contentType(MediaType.APPLICATION_JSON).content(json(map("name", "boss"))));
        requests.put("role delete", delete("/api/roles/{uuid}", waiterRole));
        requests.put("catalog", get("/api/permissions"));
        requests.put("role permissions read", get("/api/roles/{uuid}/permissions", waiterRole));
        requests.put("role permissions set", put("/api/roles/{uuid}/permissions", waiterRole).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("permissions", List.of("USER_READ")))));
        requests.put("user permissions read", get("/api/users/{uuid}/permissions", waiter));
        requests.put("user permissions set", put("/api/users/{uuid}/permissions", waiter).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("grants", List.of("USER_READ"), "denies", List.of()))));
        requests.put("audit", get("/api/audit-logs"));

        for (var entry : requests.entrySet()) {
            var response = mockMvc.perform(entry.getValue().with(asUser(waiter))).andReturn().getResponse();
            assertThat(response.getStatus()).as(entry.getKey()).isEqualTo(403);
            assertThat(JSON.readTree(response.getContentAsString()).get("message").asString())
                    .as(entry.getKey()).isEqualTo("Bu işlem için yetkiniz yok.");
        }
        assertThat(jdbc.queryForObject("select is_active from companies where uuid = ?", Boolean.class, companyA)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from role_permissions where role_id = ?", Long.class, waiterRole)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from user_permissions", Long.class)).isZero();
    }

    @Test
    void unauthenticatedRequest_returns401WithStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/permissions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Kimlik doğrulaması geçersiz."))
                .andExpect(jsonPath("$.path").value("/api/permissions"));
    }

    @Test
    void roleClaimInJwt_doesNotGrantAnything() throws Exception {
        mockMvc.perform(get("/api/users").with(jwtOf(waiter, companyA, "OWNER"))).andExpect(status().isForbidden());
    }

    // ---------- Hesaplama kuralı ----------

    @Test
    void rolePermission_grantedThenRevoked_takesEffectOnNextRequest() throws Exception {
        expectWaiterListUsers(403);
        setRolePermissions(companyA, waiterRole, "USER_READ").andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions[0]").value("USER_READ"));
        expectWaiterListUsers(200);
        setRolePermissions(companyA, waiterRole).andExpect(status().isOk());
        expectWaiterListUsers(403);
    }

    @Test
    void userGrant_allowsPermissionMissingFromRole() throws Exception {
        setUserPermissions(companyA, waiter, List.of("USER_READ"), List.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.effective[0]").value("USER_READ"));
        expectWaiterListUsers(200);
        setUserPermissions(companyA, waiter, List.of(), List.of()).andExpect(status().isOk());
        expectWaiterListUsers(403);
    }

    @Test
    void userDeny_overridesRolePermission() throws Exception {
        setRolePermissions(companyA, waiterRole, "USER_READ", "ROLE_READ").andExpect(status().isOk());
        setUserPermissions(companyA, waiter, List.of(), List.of("USER_READ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.effective.length()").value(1))
                .andExpect(jsonPath("$.effective[0]").value("ROLE_READ"));
        expectWaiterListUsers(403);
        mockMvc.perform(get("/api/roles").with(asUser(waiter))).andExpect(status().isOk());
    }

    @Test
    void grantReplacedByDeny_leavesOnlyDeny() throws Exception {
        setRolePermissions(companyA, waiterRole, "USER_READ").andExpect(status().isOk());
        setUserPermissions(companyA, waiter, List.of("USER_READ"), List.of()).andExpect(status().isOk());
        setUserPermissions(companyA, waiter, List.of(), List.of("USER_READ")).andExpect(status().isOk());

        assertThat(jdbc.queryForList("select effect from user_permissions where user_id = ?", String.class, waiter))
                .containsExactly("DENY");
        expectWaiterListUsers(403);
    }

    @Test
    void samePermissionGrantedAndDenied_isRejectedByApiAndDatabase() throws Exception {
        setUserPermissions(companyA, waiter, List.of("USER_READ"), List.of("USER_READ")).andExpect(status().isBadRequest());

        setUserPermissions(companyA, waiter, List.of("USER_READ"), List.of()).andExpect(status().isOk());
        assertThatThrownBy(() -> jdbc.update("""
                insert into user_permissions (user_id, permission_id, company_id, effect)
                select ?, uuid, ?, 'DENY' from permissions where code = 'USER_READ'""", waiter, companyA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownPermissionCode_returns400() throws Exception {
        setRolePermissions(companyA, waiterRole, "MAKE_COFFEE").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Bilinmeyen izin kodu: MAKE_COFFEE"));
    }

    @Test
    void roleChange_takesEffectOnNextRequestEvenWithOldToken() throws Exception {
        UUID managerRole = createRole(companyA, "manager");
        setRolePermissions(companyA, managerRole, "USER_READ").andExpect(status().isOk());
        var oldToken = asUser(waiter);

        mockMvc.perform(put("/api/users/{uuid}", waiter).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("username", "ali", "roleUuid", managerRole))).with(asOwner(companyA))).andExpect(status().isOk());

        mockMvc.perform(get("/api/users").with(oldToken)).andExpect(status().isOk());
    }

    // ---------- Yetki yükseltme ve kilitlenme ----------

    @Test
    void managerCannotGiveAwayPermissionsTheyDoNotHold() throws Exception {
        setRolePermissions(companyA, waiterRole, "ROLE_PERMISSION_MANAGE", "USER_PERMISSION_MANAGE").andExpect(status().isOk());

        mockMvc.perform(put("/api/roles/{uuid}/permissions", waiterRole).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("permissions", List.of("ROLE_PERMISSION_MANAGE", "USER_PERMISSION_MANAGE", "COMPANY_DEACTIVATE"))))
                        .with(asUser(waiter))).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/users/{uuid}/permissions", waiter).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("grants", List.of("COMPANY_DEACTIVATE"), "denies", List.of())))
                        .with(asUser(waiter))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/companies").with(asUser(waiter))).andExpect(status().isForbidden());
    }

    @Test
    void deniedManagerCannotLiftOwnDeny() throws Exception {
        setRolePermissions(companyA, waiterRole, "USER_PERMISSION_MANAGE", "USER_READ").andExpect(status().isOk());
        setUserPermissions(companyA, waiter, List.of(), List.of("USER_READ")).andExpect(status().isOk());

        mockMvc.perform(put("/api/users/{uuid}/permissions", waiter).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("grants", List.of(), "denies", List.of()))).with(asUser(waiter))).andExpect(status().isForbidden());
        expectWaiterListUsers(403);
    }

    @Test
    void userUpdaterCannotAssignRoleStrongerThanOwnPermissions() throws Exception {
        UUID strongRole = createRole(companyA, "strong");
        setRolePermissions(companyA, strongRole, "COMPANY_DEACTIVATE").andExpect(status().isOk());
        setRolePermissions(companyA, waiterRole, "USER_UPDATE", "USER_CREATE").andExpect(status().isOk());

        mockMvc.perform(put("/api/users/{uuid}", waiter).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("username", "ali", "roleUuid", strongRole))).with(asUser(waiter))).andExpect(status().isForbidden());
        mockMvc.perform(postJson("/api/users", map("username", "veli", "password", "password123", "roleUuid", strongRole))
                .with(asUser(waiter))).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select role_id from users where uuid = ?", UUID.class, waiter)).isEqualTo(waiterRole);
    }

    @Test
    void ownerCannotRemoveOwnPermissionManagement_andChangeIsRolledBack() throws Exception {
        setRolePermissions(companyA, ownerRoleOf(companyA), "USER_READ").andExpect(status().isConflict());
        setUserPermissions(companyA, ownerUserOf(companyA), List.of(), List.of("USER_PERMISSION_MANAGE")).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("select count(*) from role_permissions where role_id = ?", Long.class, ownerRoleOf(companyA)))
                .isEqualTo(PermissionCode.values().length);
    }

    @Test
    void managerCannotRemoveOwnPermissionManagement_andChangeIsRolledBack() throws Exception {
        setRolePermissions(companyA, waiterRole, "ROLE_PERMISSION_MANAGE", "USER_READ").andExpect(status().isOk());

        mockMvc.perform(put("/api/roles/{uuid}/permissions", waiterRole).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("permissions", List.of("USER_READ")))).with(asUser(waiter)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Kendi izin yönetimi yetkinizi kaldıramazsınız."));

        assertThat(jdbc.queryForObject("select count(*) from role_permissions where role_id = ?", Long.class, waiterRole)).isEqualTo(2);
    }

    // ---------- Tenant izolasyonu ----------

    @Test
    void permissionsOfAnotherCompanysRoleOrUser_cannotBeReadOrChanged() throws Exception {
        setRolePermissions(companyB, waiterRole, "USER_READ").andExpect(status().isNotFound());
        setUserPermissions(companyB, waiter, List.of("USER_READ"), List.of()).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/roles/{uuid}/permissions", waiterRole).with(asOwner(companyB))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{uuid}/permissions", waiter).with(asOwner(companyB))).andExpect(status().isNotFound());
        expectWaiterListUsers(403);
    }

    @Test
    void databaseRejectsPermissionRowsCrossingCompanies() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into role_permissions (role_id, permission_id, company_id)
                select ?, uuid, ? from permissions where code = 'USER_READ'""", waiterRole, companyB))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                insert into user_permissions (user_id, permission_id, company_id, effect)
                select ?, uuid, ?, 'GRANT' from permissions where code = 'USER_READ'""", waiter, companyB))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tokenCombiningUserWithAnotherCompany_returns401() throws Exception {
        mockMvc.perform(get("/api/users").with(jwtOf(ownerUserOf(companyA), companyB, "OWNER"))).andExpect(status().isUnauthorized());
    }

    // ---------- Pasifleştirme ----------

    @Test
    void deactivatedUser_existingTokenStopsWorkingImmediately() throws Exception {
        setRolePermissions(companyA, waiterRole, "USER_READ").andExpect(status().isOk());
        var token = asUser(waiter);
        mockMvc.perform(get("/api/users").with(token)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/users/{uuid}", waiter).with(asOwner(companyA))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users").with(token)).andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedCompany_onlyReactivationWorks() throws Exception {
        var owner = asOwner(companyA);
        mockMvc.perform(delete("/api/companies").with(owner)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users").with(owner)).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/companies/activate").with(asUser(waiter))).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/companies/activate").with(owner)).andExpect(status().isOk());
        mockMvc.perform(get("/api/users").with(owner)).andExpect(status().isOk());
    }

    @Test
    void userCannotDeactivateThemselves() throws Exception {
        mockMvc.perform(delete("/api/users/{uuid}", ownerUserOf(companyA)).with(asOwner(companyA))).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select is_active from users where uuid = ?", Boolean.class, ownerUserOf(companyA))).isTrue();
    }

    @Test
    void roleWithPermissions_canStillBeDeleted() throws Exception {
        UUID role = createRole(companyA, "temp");
        setRolePermissions(companyA, role, "USER_READ").andExpect(status().isOk());
        mockMvc.perform(delete("/api/roles/{uuid}", role).with(asOwner(companyA))).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from role_permissions where role_id = ?", Long.class, role)).isZero();
    }
}
