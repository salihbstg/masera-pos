package com.maserapos.integration;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Company ↔ Role ↔ User ilişkilerini uçtan uca (HTTP + gerçek PostgreSQL) doğrular. */
class CompanyUserRoleRelationshipIntegrationTest extends AbstractIntegrationTest {

    @Test
    void companyOnboarding_createsOwnerUserWhoseRoleAndCompanyMatchCreatedCompany() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(get("/api/users").with(asOwner(companyUuid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].username").value("owner"))
                .andExpect(jsonPath("$.content[0].companyUuid").value(companyUuid.toString()))
                .andExpect(jsonPath("$.content[0].roleUuid").value(ownerRoleOf(companyUuid).toString()))
                .andExpect(jsonPath("$.content[0].roleName").value("OWNER"))
                .andExpect(jsonPath("$.content[0].createdByUuid").doesNotExist());
    }

    @Test
    void ownerRole_belongsToCompanyOfOwnerUser() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(get("/api/roles/{uuid}", ownerRoleOf(companyUuid)).with(asOwner(companyUuid)))
                .andExpect(jsonPath("$.companyUuid").value(companyUuid.toString()))
                .andExpect(jsonPath("$.name").value("OWNER"));
    }

    @Test
    void sameUsernameAndRoleNameInTwoCompanies_staySeparatedPerCompany() throws Exception {
        UUID companyA = createCompany("Company A", "a@example.com");
        UUID companyB = createCompany("Company B", "b@example.com");
        UUID roleA = createRole(companyA, "waiter");
        UUID roleB = createRole(companyB, "waiter");

        UUID userA = createUser(companyA, roleA, "ali");
        UUID userB = createUser(companyB, roleB, "ali");

        assertThat(userA).isNotEqualTo(userB);
        mockMvc.perform(get("/api/users/{uuid}", userA).with(asOwner(companyA)))
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.roleUuid").value(roleA.toString()));
        mockMvc.perform(get("/api/users/{uuid}", userB).with(asOwner(companyB)))
                .andExpect(jsonPath("$.companyUuid").value(companyB.toString()))
                .andExpect(jsonPath("$.roleUuid").value(roleB.toString()));
    }

    @Test
    void manyUsers_canShareTheSameRoleOfTheirCompany() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID waiter = createRole(companyUuid, "waiter");

        createUser(companyUuid, waiter, "ali");
        createUser(companyUuid, waiter, "veli");

        Integer usersWithRole = jdbc.queryForObject("select count(*) from users where role_id = ?", Integer.class, waiter);
        assertThat(usersWithRole).isEqualTo(2);
    }

    @Test
    void renamingRole_isReflectedInRoleNameOfItsUsers() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID waiter = createRole(companyUuid, "waiter");
        UUID user = createUser(companyUuid, waiter, "ali");

        mockMvc.perform(put("/api/roles/{uuid}", waiter).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("name", "senior waiter"))).with(asOwner(companyUuid))).andExpect(status().isOk());

        mockMvc.perform(get("/api/users/{uuid}", user).with(asOwner(companyUuid)))
                .andExpect(jsonPath("$.roleName").value("senior waiter"));
    }

    @Test
    void usersCreatedByOwner_referenceOwnerAsCreator() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID waiter = createRole(companyUuid, "waiter");
        UUID owner = ownerUserOf(companyUuid);

        mockMvc.perform(postJsonAs(companyUuid, "/api/users", map("username", "ali",
                        "password", "password123", "roleUuid", waiter)))
                .andExpect(status().isCreated());

        UUID createdBy = jdbc.queryForObject("select created_by from users where username = 'ali'", UUID.class);
        assertThat(createdBy).isEqualTo(owner);
    }

    @Test
    void users_alwaysReferenceRoleOfSameCompanyInDatabase() throws Exception {
        UUID companyA = createCompany("Company A", "a@example.com");
        UUID companyB = createCompany("Company B", "b@example.com");
        createUser(companyA, createRole(companyA, "waiter"), "ali");
        createUser(companyB, createRole(companyB, "waiter"), "veli");

        List<Map<String, Object>> mismatches = jdbc.queryForList(
                "select u.uuid from users u join roles r on r.uuid = u.role_id where r.company_id <> u.company_id");

        assertThat(mismatches).isEmpty();
    }

    @Test
    void userCreatedByNonOwnerUser_referencesThatUserAsCreator() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");
        UUID waiter = createRole(companyUuid, "waiter");
        UUID ali = createUser(companyUuid, waiter, "ali");
        setRolePermissions(companyUuid, waiter, "USER_CREATE").andExpect(status().isOk());

        mockMvc.perform(postJson("/api/users", map("username", "veli", "password", "password123", "roleUuid", waiter))
                        .with(asUser(ali)))
                .andExpect(status().isCreated());

        UUID createdBy = jdbc.queryForObject("select created_by from users where username = 'veli'", UUID.class);
        assertThat(createdBy).isEqualTo(ali);
    }

    @Test
    void deactivatingCompany_doesNotDeactivateItsUsers() throws Exception {
        // Mevcut davranışın belgelenmesi: şirket pasifleştirildiğinde kullanıcılar aktif kalır.
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/companies")
                        .with(asOwner(companyUuid)))
                .andExpect(status().isNoContent());

        Boolean ownerActive = jdbc.queryForObject("select is_active from users where uuid = ?", Boolean.class, ownerUserOf(companyUuid));
        assertThat(ownerActive).isTrue();
    }
}
