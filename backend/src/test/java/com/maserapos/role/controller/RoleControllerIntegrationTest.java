package com.maserapos.role.controller;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RoleControllerIntegrationTest extends AbstractIntegrationTest {

    private UUID companyA;
    private UUID companyB;

    @BeforeEach
    void setUpCompanies() throws Exception {
        companyA = createCompany("Company A", "a@example.com");
        companyB = createCompany("Company B", "b@example.com");
    }

    // ---------- POST ----------

    @Test
    void createRole_validRequest_returns201WithBody() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "waiter")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").isNotEmpty())
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void createRole_nameWithSpaces_isTrimmed() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "  waiter  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void createRole_companyUuidInBody_isIgnoredAndJwtCompanyIsUsed() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyB, "name", "waiter"))
                        .with(asOwner(companyA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()));

        assertThat(jdbc.queryForObject("select count(*) from roles where company_id = ? and name = 'waiter'",
                Integer.class, companyB)).isZero();
    }

    @Test
    void createRole_unknownCompany_returns401() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("name", "waiter"))
                        .with(jwtOf(UUID.randomUUID(), UUID.randomUUID(), "OWNER")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Kimlik doğrulaması geçersiz."));
    }

    @Test
    void createRole_duplicateNameInSameCompany_returns409() throws Exception {
        createRole(companyA, "waiter");

        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "waiter")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu şirkette aynı isimde bir rol zaten var."));
    }

    @Test
    void createRole_duplicateNameWithDifferentCaseInSameCompany_returns409() throws Exception {
        createRole(companyA, "Chef");

        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "CHEF")))
                .andExpect(status().isConflict());
    }

    @Test
    void createRole_sameNameInDifferentCompany_returns201() throws Exception {
        createRole(companyA, "waiter");

        mockMvc.perform(postJsonAs(companyB, "/api/roles", map("name", "waiter")))
                .andExpect(status().isCreated());
    }

    @Test
    void createRole_ownerRoleAlreadyCreatedByCompanyOnboarding_returns409() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "OWNER")))
                .andExpect(status().isConflict());
    }

    @Test
    void createRole_blankName_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("name")));
    }

    @Test
    void createRole_nameTooShort_returns400() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "a")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRole_nameTooLong_returns400() throws Exception {
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "x".repeat(51))))
                .andExpect(status().isBadRequest());
    }

    // ---------- GET ----------

    @Test
    void getRole_existingUuid_returns200() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(get("/api/roles/{uuid}", roleUuid).with(asOwner(companyA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(roleUuid.toString()))
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void getRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(get("/api/roles/{uuid}", UUID.randomUUID()).with(asOwner(companyA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Rol bulunamadı."));
    }

    @Test
    void getRole_malformedUuid_returns400() throws Exception {
        mockMvc.perform(get("/api/roles/{uuid}", "xyz").with(asOwner(companyA))).andExpect(status().isBadRequest());
    }

    @Test
    void getRoles_returnsOnlyRolesOfAuthenticatedCompany() throws Exception {
        createRole(companyA, "waiter");
        createRole(companyB, "waiter");

        // A şirketi: otomatik OWNER + waiter. B şirketinin rolleri görünmez.
        mockMvc.perform(get("/api/roles").with(asOwner(companyA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].companyUuid").value(everyItem(is(companyA.toString()))));
    }

    @Test
    void getRoles_returnsAuthenticatedCompanysRolesSortedByName() throws Exception {
        createRole(companyA, "WAITER");
        createRole(companyA, "CASHIER");
        createRole(companyB, "CHEF");

        MvcResult result = mockMvc.perform(get("/api/roles").with(asOwner(companyA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andReturn();

        assertThat(body(result).get("content").valueStream().map(n -> n.get("name").asString()))
                .containsExactly("CASHIER", "OWNER", "WAITER");
    }

    @Test
    void getRoles_companyUuidQueryParam_isIgnoredAndJwtCompanyIsUsed() throws Exception {
        createRole(companyB, "chef");

        mockMvc.perform(get("/api/roles").param("companyUuid", companyB.toString()).with(asOwner(companyA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].companyUuid").value(companyA.toString()));
    }

    @Test
    void getRoles_unknownSortProperty_returns400WithControlledMessage() throws Exception {
        mockMvc.perform(get("/api/roles").param("sort", "doesNotExist").with(asOwner(companyA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Geçersiz sıralama alanı: doesNotExist"));
    }

    @Test
    void getRoles_sortByNonAllowlistedProperty_returns400() throws Exception {
        for (String property : new String[]{"uuid", "company.companyName", "Name"}) {
            mockMvc.perform(get("/api/roles").param("sort", property).with(asOwner(companyA)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void getRoles_sortByName_descending_returns200() throws Exception {
        createRole(companyA, "WAITER");

        MvcResult result = mockMvc.perform(get("/api/roles").param("sort", "name,desc").with(asOwner(companyA)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(body(result).get("content").valueStream().map(n -> n.get("name").asString()))
                .containsExactly("WAITER", "OWNER");
    }

    @Test
    void createRole_duplicateNameDifferingOnlyByCaseOfLetterI_returns409() throws Exception {
        createRole(companyA, "Kitchen");

        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "KITCHEN")))
                .andExpect(status().isConflict());
        mockMvc.perform(postJsonAs(companyA, "/api/roles", map("name", "kitchen")))
                .andExpect(status().isConflict());
    }

    // ---------- Şirketler arası izolasyon ----------

    @Test
    void getRole_roleOfAnotherCompany_returns404() throws Exception {
        UUID roleOfB = createRole(companyB, "waiter");

        mockMvc.perform(get("/api/roles/{uuid}", roleOfB).with(asOwner(companyA)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateRole_roleOfAnotherCompany_returns404AndKeepsName() throws Exception {
        UUID roleOfB = createRole(companyB, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleOfB).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("name", "hacked")))
                        .with(asOwner(companyA)))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("select name from roles where uuid = ?", String.class, roleOfB)).isEqualTo("waiter");
    }

    @Test
    void deleteRole_roleOfAnotherCompany_returns404AndKeepsRole() throws Exception {
        UUID roleOfB = createRole(companyB, "waiter");

        mockMvc.perform(delete("/api/roles/{uuid}", roleOfB).with(asOwner(companyA)))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("select count(*) from roles where uuid = ?", Integer.class, roleOfB)).isEqualTo(1);
    }

    // ---------- Kimlik doğrulama ----------

    @Test
    void roleEndpoints_withoutJwt_return401() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(postJson("/api/roles", map("name", "chef"))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/roles")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/roles/{uuid}", roleUuid)).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("name", "chef")))).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/roles/{uuid}", roleUuid)).andExpect(status().isUnauthorized());
    }

    @Test
    void roleEndpoints_withInvalidBearerToken_return401() throws Exception {
        mockMvc.perform(get("/api/roles").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- PUT ----------

    @Test
    void updateRole_validRequest_returns200AndPersists() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", " head waiter "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("head waiter"));

        String stored = jdbc.queryForObject("select name from roles where uuid = ?", String.class, roleUuid);
        assertThat(stored).isEqualTo("head waiter");
    }

    @Test
    void updateRole_sameNameAsItself_returns200() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isOk());
    }

    @Test
    void updateRole_nameOfAnotherRoleInSameCompany_returns409() throws Exception {
        createRole(companyA, "waiter");
        UUID cashier = createRole(companyA, "cashier");

        mockMvc.perform(put("/api/roles/{uuid}", cashier).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isConflict());
    }

    @Test
    void updateRole_nameOfRoleInAnotherCompany_returns200() throws Exception {
        createRole(companyB, "waiter");
        UUID cashier = createRole(companyA, "cashier");

        mockMvc.perform(put("/api/roles/{uuid}", cashier).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isOk());
    }

    @Test
    void updateRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(put("/api/roles/{uuid}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateRole_blankName_returns400() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
                        .with(asOwner(companyA))
                        .content(json(map("name", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("name")));
    }

    // ---------- DELETE ----------

    @Test
    void deleteRole_unusedRole_returns204AndRemovesRow() throws Exception {
        UUID roleUuid = createRole(companyA, "temp");

        mockMvc.perform(delete("/api/roles/{uuid}", roleUuid).with(asOwner(companyA))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/roles/{uuid}", roleUuid).with(asOwner(companyA))).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from roles where uuid = ?", Integer.class, roleUuid)).isZero();
    }

    @Test
    void deleteRole_roleAssignedToUser_returns409AndKeepsRole() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");
        createUser(companyA, roleUuid, "ali");

        mockMvc.perform(delete("/api/roles/{uuid}", roleUuid).with(asOwner(companyA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu role atanmış kullanıcılar var, silinemez."));

        assertThat(jdbc.queryForObject("select count(*) from roles where uuid = ?", Integer.class, roleUuid)).isEqualTo(1);
    }

    @Test
    void deleteRole_ownerRoleUsedByRootUser_returns409() throws Exception {
        mockMvc.perform(delete("/api/roles/{uuid}", ownerRoleOf(companyA)).with(asOwner(companyA))).andExpect(status().isConflict());
    }

    @Test
    void deleteRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(delete("/api/roles/{uuid}", UUID.randomUUID()).with(asOwner(companyA))).andExpect(status().isNotFound());
    }
}
