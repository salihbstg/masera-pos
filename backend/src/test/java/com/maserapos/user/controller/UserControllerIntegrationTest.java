package com.maserapos.user.controller;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerIntegrationTest extends AbstractIntegrationTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private UUID companyA;
    private UUID companyB;
    private UUID waiterRoleA;
    private UUID waiterRoleB;

    @BeforeEach
    void setUpCompanies() throws Exception {
        companyA = createCompany("Company A", "a@example.com");
        companyB = createCompany("Company B", "b@example.com");
        waiterRoleA = createRole(companyA, "waiter");
        waiterRoleB = createRole(companyB, "waiter");
    }

    private String storedPasswordOf(UUID userUuid) {
        return jdbc.queryForObject("select password from users where uuid = ?", String.class, userUuid);
    }

    // ---------- POST ----------

    @Test
    void createUser_validRequest_returns201WithRelationInfo() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").isNotEmpty())
                .andExpect(jsonPath("$.companyUuid").value(companyA.toString()))
                .andExpect(jsonPath("$.username").value("ali"))
                .andExpect(jsonPath("$.roleUuid").value(waiterRoleA.toString()))
                .andExpect(jsonPath("$.roleName").value("waiter"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createUser_validRequest_responseDoesNotExposePasswordOrHash() throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                "password", "password123", "roleUuid", waiterRoleA))).andReturn();

        String responseBody = result.getResponse().getContentAsString();

        assertThat(responseBody).doesNotContain("password").doesNotContain("$2");
    }

    @Test
    void createUser_validRequest_storesBcryptHashInDatabase() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        String stored = storedPasswordOf(userUuid);

        assertThat(stored).isNotEqualTo("password123");
        assertThat(encoder.matches("password123", stored)).isTrue();
    }

    @Test
    void createUser_usernameWithSpaces_isTrimmed() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "  ali  ",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("ali"));
    }

    @Test
    void createUser_sameUsernameInSameCompany_returns409() throws Exception {
        createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu şirkette aynı kullanıcı adı zaten var."));
    }

    @Test
    void createUser_sameUsernameWithDifferentCaseInSameCompany_returns409() throws Exception {
        createUser(companyA, waiterRoleA, "Bob");

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "BOB",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isConflict());
    }

    @Test
    void createUser_sameUsernameDifferingByUppercaseI_returns409() throws Exception {
        // Locale/collation'dan bağımsız olarak "Ali" ve "ALI" aynı kullanıcı adı sayılmalıdır.
        createUser(companyA, waiterRoleA, "Ali");

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ALI",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isConflict());
    }

    @Test
    void createUser_sameUsernameInDifferentCompanies_returns201() throws Exception {
        createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyB, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleB)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyUuid").value(companyB.toString()));
    }

    @Test
    void createUser_usernameOwnerAlreadyCreatedByCompanyOnboarding_returns409() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "owner",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isConflict());
    }

    @Test
    void createUser_unknownCompany_returns404() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", UUID.randomUUID(), "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Şirket bulunamadı."));
    }

    @Test
    void createUser_unknownRole_returns404() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void createUser_roleOfAnotherCompany_returns400AndCreatesNothing() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Rol bu şirkete ait değil."));

        assertThat(jdbc.queryForObject("select count(*) from users where username = 'ali'", Integer.class)).isZero();
    }

    @Test
    void createUser_creatorFromSameCompany_setsCreatedBy() throws Exception {
        UUID ownerUser = ownerUserOf(companyA);

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA, "createdByUuid", ownerUser)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdByUuid").value(ownerUser.toString()));
    }

    @Test
    void createUser_creatorFromAnotherCompany_returns400() throws Exception {
        UUID foreignOwner = ownerUserOf(companyB);

        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA, "createdByUuid", foreignOwner)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Oluşturan kullanıcı aynı şirkete ait olmalıdır."));
    }

    @Test
    void createUser_unknownCreator_returns404() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", waiterRoleA, "createdByUuid", UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void createUser_missingCompany_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJson("/api/users", map("username", "ali", "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("companyUuid")));
    }

    @Test
    void createUser_missingRole_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali", "password", "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("roleUuid")));
    }

    @Test
    void createUser_blankUsername_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "  ",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("username")));
    }

    @Test
    void createUser_usernameTooShort_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ab",
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUser_usernameTooLong_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "x".repeat(51),
                        "password", "password123", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUser_passwordTooShort_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "short", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")));
    }

    @Test
    void createUser_missingPassword_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali", "roleUuid", waiterRoleA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")));
    }

    @Test
    void createUser_passwordWithinCharLimitButOver72Bytes_doesNotFailWithServerError() throws Exception {
        // 40 karakter "ş" = 80 byte. @Size(max = 72) karakter sayar, BCrypt 72 byte sınırı uygular.
        MvcResult result = mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                "password", "ş".repeat(40), "roleUuid", waiterRoleA))).andReturn();

        assertThat(result.getResponse().getStatus()).isLessThan(500);
    }

    @Test
    void createUser_malformedRoleUuid_returns400() throws Exception {
        mockMvc.perform(postJson("/api/users", map("companyUuid", companyA, "username", "ali",
                        "password", "password123", "roleUuid", "not-a-uuid")))
                .andExpect(status().isBadRequest());
    }

    // ---------- GET ----------

    @Test
    void getUser_existingUuid_returns200() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(get("/api/users/{uuid}", userUuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(userUuid.toString()))
                .andExpect(jsonPath("$.username").value("ali"))
                .andExpect(jsonPath("$.roleName").value("waiter"));
    }

    @Test
    void getUser_unknownUuid_returns404() throws Exception {
        mockMvc.perform(get("/api/users/{uuid}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Kullanıcı bulunamadı."));
    }

    @Test
    void getUser_malformedUuid_returns400() throws Exception {
        mockMvc.perform(get("/api/users/{uuid}", "x")).andExpect(status().isBadRequest());
    }

    @Test
    void getUsers_filteredByCompany_returnsOnlyThatCompanysUsersSortedByUsername() throws Exception {
        createUser(companyA, waiterRoleA, "zeynep");
        createUser(companyA, waiterRoleA, "ahmet");
        createUser(companyB, waiterRoleB, "mehmet");

        MvcResult result = mockMvc.perform(get("/api/users").param("companyUuid", companyA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andReturn();

        assertThat(body(result).get("content").valueStream().map(n -> n.get("username").asString()))
                .containsExactly("ahmet", "owner", "zeynep");
    }

    @Test
    void getUsers_filteredByActiveFlag_returnsOnlyMatching() throws Exception {
        UUID ali = createUser(companyA, waiterRoleA, "ali");
        createUser(companyA, waiterRoleA, "veli");
        mockMvc.perform(delete("/api/users/{uuid}", ali));

        mockMvc.perform(get("/api/users").param("companyUuid", companyA.toString()).param("isActive", "false"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].username").value("ali"));
        mockMvc.perform(get("/api/users").param("companyUuid", companyA.toString()).param("isActive", "true"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void getUsers_withoutFilters_returnsUsersOfAllCompanies() throws Exception {
        // Mevcut davranış: şirket filtresi verilmezse tüm şirketlerin kullanıcıları listelenir (2 owner).
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void getUsers_pagination_returnsRequestedSlice() throws Exception {
        createUser(companyA, waiterRoleA, "ahmet");
        createUser(companyA, waiterRoleA, "zeynep");

        mockMvc.perform(get("/api/users").param("companyUuid", companyA.toString()).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void getUsers_unknownSortProperty_returns4xxNotServerError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users").param("sort", "doesNotExist")).andReturn();

        assertThat(result.getResponse().getStatus()).isBetween(400, 499);
    }

    // ---------- PUT ----------

    @Test
    void updateUser_changeUsernameAndRole_returns200AndPersists() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");
        UUID cashier = createRole(companyA, "cashier");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", " veli ", "roleUuid", cashier))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("veli"))
                .andExpect(jsonPath("$.roleUuid").value(cashier.toString()))
                .andExpect(jsonPath("$.roleName").value("cashier"));

        assertThat(jdbc.queryForObject("select role_id from users where uuid = ?", UUID.class, userUuid)).isEqualTo(cashier);
    }

    @Test
    void updateUser_withoutPassword_keepsExistingPasswordHash() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");
        String before = storedPasswordOf(userUuid);

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleA))))
                .andExpect(status().isOk());

        assertThat(storedPasswordOf(userUuid)).isEqualTo(before);
    }

    @Test
    void updateUser_withNewPassword_replacesHash() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "password", "brandNewPass1", "roleUuid", waiterRoleA))))
                .andExpect(status().isOk());

        String stored = storedPasswordOf(userUuid);
        assertThat(encoder.matches("brandNewPass1", stored)).isTrue();
        assertThat(encoder.matches("password123", stored)).isFalse();
    }

    @Test
    void updateUser_keepingOwnUsername_returns200() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleA))))
                .andExpect(status().isOk());
    }

    @Test
    void updateUser_usernameOfAnotherUserInSameCompany_returns409() throws Exception {
        createUser(companyA, waiterRoleA, "ali");
        UUID veli = createUser(companyA, waiterRoleA, "veli");

        mockMvc.perform(put("/api/users/{uuid}", veli).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleA))))
                .andExpect(status().isConflict());
    }

    @Test
    void updateUser_usernameOfUserInAnotherCompany_returns200() throws Exception {
        createUser(companyB, waiterRoleB, "ali");
        UUID veli = createUser(companyA, waiterRoleA, "veli");

        mockMvc.perform(put("/api/users/{uuid}", veli).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleA))))
                .andExpect(status().isOk());
    }

    @Test
    void updateUser_roleOfAnotherCompany_returns400AndKeepsRole() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleB))))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select role_id from users where uuid = ?", UUID.class, userUuid)).isEqualTo(waiterRoleA);
    }

    @Test
    void updateUser_unknownUser_returns404() throws Exception {
        mockMvc.perform(put("/api/users/{uuid}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", waiterRoleA))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateUser_unknownRole_returns404() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "ali", "roleUuid", UUID.randomUUID()))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateUser_invalidBody_returns400() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(put("/api/users/{uuid}", userUuid).contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("username", "", "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("username")))
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")))
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("roleUuid")));
    }

    // ---------- DELETE / activate ----------

    @Test
    void deleteUser_existingUser_returns204AndSoftDeletes() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");

        mockMvc.perform(delete("/api/users/{uuid}", userUuid)).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select is_active from users where uuid = ?", Boolean.class, userUuid)).isFalse();
        mockMvc.perform(get("/api/users/{uuid}", userUuid)).andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    void deleteUser_unknownUser_returns404() throws Exception {
        mockMvc.perform(delete("/api/users/{uuid}", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void activateUser_inactiveUser_returns200AndActive() throws Exception {
        UUID userUuid = createUser(companyA, waiterRoleA, "ali");
        mockMvc.perform(delete("/api/users/{uuid}", userUuid));

        mockMvc.perform(patch("/api/users/{uuid}/activate", userUuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void activateUser_unknownUser_returns404() throws Exception {
        mockMvc.perform(patch("/api/users/{uuid}/activate", UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
