package com.maserapos.role.controller;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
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
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "waiter")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").isNotEmpty())
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void createRole_nameWithSpaces_isTrimmed() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "  waiter  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void createRole_unknownCompany_returns404() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", UUID.randomUUID(), "name", "waiter")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Şirket bulunamadı."));
    }

    @Test
    void createRole_duplicateNameInSameCompany_returns409() throws Exception {
        createRole(companyA, "waiter");

        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "waiter")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu şirkette aynı isimde bir rol zaten var."));
    }

    @Test
    void createRole_duplicateNameWithDifferentCaseInSameCompany_returns409() throws Exception {
        createRole(companyA, "Chef");

        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "CHEF")))
                .andExpect(status().isConflict());
    }

    @Test
    void createRole_sameNameInDifferentCompany_returns201() throws Exception {
        createRole(companyA, "waiter");

        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyB, "name", "waiter")))
                .andExpect(status().isCreated());
    }

    @Test
    void createRole_nameOwnerAlreadyCreatedByCompanyOnboarding_returns409() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "owner")))
                .andExpect(status().isConflict());
    }

    @Test
    void createRole_missingCompany_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("name", "waiter")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("companyUuid")));
    }

    @Test
    void createRole_blankName_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("name")));
    }

    @Test
    void createRole_nameTooShort_returns400() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "a")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRole_nameTooLong_returns400() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", companyA, "name", "x".repeat(51))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRole_malformedCompanyUuid_returns400() throws Exception {
        mockMvc.perform(postJson("/api/roles", map("companyUuid", "not-a-uuid", "name", "waiter")))
                .andExpect(status().isBadRequest());
    }

    // ---------- GET ----------

    @Test
    void getRole_existingUuid_returns200() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(get("/api/roles/{uuid}", roleUuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(roleUuid.toString()))
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.name").value("waiter"));
    }

    @Test
    void getRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(get("/api/roles/{uuid}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Rol bulunamadı."));
    }

    @Test
    void getRole_malformedUuid_returns400() throws Exception {
        mockMvc.perform(get("/api/roles/{uuid}", "xyz")).andExpect(status().isBadRequest());
    }

    @Test
    void getRoles_withoutFilter_returnsRolesOfAllCompanies() throws Exception {
        createRole(companyA, "waiter");
        createRole(companyB, "waiter");

        // 2 adet otomatik "owner" + 2 adet "waiter"
        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void getRoles_filteredByCompany_returnsOnlyThatCompanysRolesSortedByName() throws Exception {
        createRole(companyA, "waiter");
        createRole(companyA, "cashier");
        createRole(companyB, "chef");

        MvcResult result = mockMvc.perform(get("/api/roles").param("companyUuid", companyA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andReturn();

        assertThat(body(result).get("content").valueStream().map(n -> n.get("name").asString()))
                .containsExactly("cashier", "owner", "waiter");
    }

    @Test
    void getRoles_malformedCompanyFilter_returns400() throws Exception {
        mockMvc.perform(get("/api/roles").param("companyUuid", "nope")).andExpect(status().isBadRequest());
    }

    // ---------- PUT ----------

    @Test
    void updateRole_validRequest_returns200AndPersists() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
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
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isOk());
    }

    @Test
    void updateRole_nameOfAnotherRoleInSameCompany_returns409() throws Exception {
        createRole(companyA, "waiter");
        UUID cashier = createRole(companyA, "cashier");

        mockMvc.perform(put("/api/roles/{uuid}", cashier).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isConflict());
    }

    @Test
    void updateRole_nameOfRoleInAnotherCompany_returns200() throws Exception {
        createRole(companyB, "waiter");
        UUID cashier = createRole(companyA, "cashier");

        mockMvc.perform(put("/api/roles/{uuid}", cashier).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isOk());
    }

    @Test
    void updateRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(put("/api/roles/{uuid}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("name", "waiter"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateRole_blankName_returns400() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");

        mockMvc.perform(put("/api/roles/{uuid}", roleUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("name", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("name")));
    }

    // ---------- DELETE ----------

    @Test
    void deleteRole_unusedRole_returns204AndRemovesRow() throws Exception {
        UUID roleUuid = createRole(companyA, "temp");

        mockMvc.perform(delete("/api/roles/{uuid}", roleUuid)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/roles/{uuid}", roleUuid)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from roles where uuid = ?", Integer.class, roleUuid)).isZero();
    }

    @Test
    void deleteRole_roleAssignedToUser_returns409AndKeepsRole() throws Exception {
        UUID roleUuid = createRole(companyA, "waiter");
        createUser(companyA, roleUuid, "ali");

        mockMvc.perform(delete("/api/roles/{uuid}", roleUuid))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu role atanmış kullanıcılar var, silinemez."));

        assertThat(jdbc.queryForObject("select count(*) from roles where uuid = ?", Integer.class, roleUuid)).isEqualTo(1);
    }

    @Test
    void deleteRole_ownerRoleUsedByRootUser_returns409() throws Exception {
        mockMvc.perform(delete("/api/roles/{uuid}", ownerRoleOf(companyA))).andExpect(status().isConflict());
    }

    @Test
    void deleteRole_unknownUuid_returns404() throws Exception {
        mockMvc.perform(delete("/api/roles/{uuid}", UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
