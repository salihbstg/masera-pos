package com.maserapos.company.controller;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CompanyControllerIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> validCreateBody() {
        return map("companyName", "Masera Cafe", "contactEmail", "info@masera.com",
                "password", "password123", "phone", "+905551234567");
    }

    // ---------- POST /api/companies ----------

    @Test
    void createCompany_validRequest_returns201WithCompanyBody() throws Exception {
        mockMvc.perform(postJson("/api/companies", validCreateBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").isNotEmpty())
                .andExpect(jsonPath("$.companyName").value("Masera Cafe"))
                .andExpect(jsonPath("$.contactEmail").value("info@masera.com"))
                .andExpect(jsonPath("$.phone").value("+905551234567"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createCompany_validRequest_responseDoesNotExposePassword() throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/companies", validCreateBody())).andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("password");
    }

    @Test
    void createCompany_validRequest_returnsParsableUuid() throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/companies", validCreateBody())).andReturn();

        UUID uuid = UUID.fromString(body(result).get("uuid").asString());

        assertThat(uuid).isNotNull();
    }

    @Test
    void createCompany_validRequest_createsOwnerRoleBelongingToCompany() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        Integer ownerRoles = jdbc.queryForObject(
                "select count(*) from roles where company_id = ? and name = 'OWNER'", Integer.class, companyUuid);

        assertThat(ownerRoles).isEqualTo(1);
    }

    @Test
    void createCompany_validRequest_createsOwnerUserLinkedToCompanyAndOwnerRole() throws Exception {
        UUID companyUuid = createCompany("Masera Cafe", "info@masera.com");

        Map<String, Object> owner = jdbc.queryForMap(
                "select company_id, role_id, created_by, is_active from users where username = 'owner'");

        assertThat(owner.get("company_id")).isEqualTo(companyUuid);
        assertThat(owner.get("role_id")).isEqualTo(ownerRoleOf(companyUuid));
        assertThat(owner.get("created_by")).isNull();
        assertThat(owner.get("is_active")).isEqualTo(true);
    }

    @Test
    void createCompany_validRequest_storesOwnerPasswordAsBcryptHash() throws Exception {
        mockMvc.perform(postJson("/api/companies", validCreateBody())).andExpect(status().isCreated());

        String stored = jdbc.queryForObject("select password from users where username = 'owner'", String.class);

        assertThat(stored).isNotEqualTo("password123");
        assertThat(new BCryptPasswordEncoder().matches("password123", stored)).isTrue();
    }

    @Test
    void createCompany_twoCompanies_eachGetsItsOwnOwnerRoleAndUser() throws Exception {
        UUID first = createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");

        assertThat(ownerRoleOf(first)).isNotEqualTo(ownerRoleOf(second));
        assertThat(ownerUserOf(first)).isNotEqualTo(ownerUserOf(second));
    }

    @Test
    void createCompany_nameWithSpacesAndEmailWithUppercase_areTrimmedAndLowercased() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "  Masera Cafe  ",
                        "contactEmail", "Sales@Masera.Com", "password", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value("Masera Cafe"))
                .andExpect(jsonPath("$.contactEmail").value("sales@masera.com"));
    }

    @Test
    void createCompany_emailWithSurroundingSpaces_isRejectedByValidationBeforeServiceTrim() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera Cafe",
                        "contactEmail", " sales@masera.com ", "password", "password123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCompany_emailContainingUppercaseI_isLowercasedToAsciiI() throws Exception {
        // Locale'den bağımsız olması gerekir: "INFO" -> "info" (Türkçe locale'de "ınfo" olmamalı).
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera Cafe",
                        "contactEmail", "INFO@MASERA.COM", "password", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contactEmail").value("info@masera.com"));
    }

    @Test
    void createCompany_withoutPhone_returns201AndNullPhone() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera Cafe",
                        "contactEmail", "info@masera.com", "password", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").doesNotExist());
    }

    @Test
    void createCompany_duplicateEmail_returns409() throws Exception {
        createCompany("First Company", "info@masera.com");

        mockMvc.perform(postJson("/api/companies", map("companyName", "Other Company",
                        "contactEmail", "info@masera.com", "password", "password123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Bu email ile kayıtlı bir şirket zaten var."));
    }

    @Test
    void createCompany_duplicateEmailWithDifferentCase_returns409() throws Exception {
        createCompany("First Company", "sales@masera.com");

        mockMvc.perform(postJson("/api/companies", map("companyName", "Other Company",
                        "contactEmail", "SALES@MASERA.COM", "password", "password123")))
                .andExpect(status().isConflict());
    }

    @Test
    void createCompany_duplicateEmailDifferingByUppercaseI_returns409() throws Exception {
        // Locale'den bağımsız olması gerekir (Türkçe locale'de "I".toLowerCase() == "ı").
        createCompany("First Company", "info@masera.com");

        mockMvc.perform(postJson("/api/companies", map("companyName", "Other Company",
                        "contactEmail", "INFO@MASERA.COM", "password", "password123")))
                .andExpect(status().isConflict());
    }

    @Test
    void createCompany_duplicatePhone_returns409() throws Exception {
        mockMvc.perform(postJson("/api/companies", validCreateBody())).andExpect(status().isCreated());

        mockMvc.perform(postJson("/api/companies", map("companyName", "Other Company",
                        "contactEmail", "other@masera.com", "password", "password123", "phone", "+905551234567")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Bu telefon ile kayıtlı bir şirket zaten var."));
    }

    @Test
    void createCompany_duplicateEmail_doesNotCreateExtraRolesOrUsers() throws Exception {
        createCompany("First Company", "info@masera.com");
        mockMvc.perform(postJson("/api/companies", map("companyName", "Other Company",
                "contactEmail", "info@masera.com", "password", "password123")));

        assertThat(jdbc.queryForObject("select count(*) from roles", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from users", Integer.class)).isEqualTo(1);
    }

    @Test
    void createCompany_sameNameDifferentEmail_returns201() throws Exception {
        createCompany("Same Name", "a@example.com");

        mockMvc.perform(postJson("/api/companies", map("companyName", "Same Name",
                        "contactEmail", "b@example.com", "password", "password123")))
                .andExpect(status().isCreated());
    }

    @Test
    void createCompany_blankCompanyName_returns400WithFieldError() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "   ",
                        "contactEmail", "info@masera.com", "password", "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Doğrulama hatası."))
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("companyName")));
    }

    @Test
    void createCompany_companyNameTooShort_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "ab",
                        "contactEmail", "info@masera.com", "password", "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("companyName")));
    }

    @Test
    void createCompany_companyNameTooLong_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "x".repeat(51),
                        "contactEmail", "info@masera.com", "password", "password123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCompany_invalidEmailFormat_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "not-an-email", "password", "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("contactEmail")));
    }

    @Test
    void createCompany_missingEmail_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera", "password", "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("contactEmail")));
    }

    @Test
    void createCompany_passwordTooShort_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "info@masera.com", "password", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")));
    }

    @Test
    void createCompany_passwordTooLong_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "info@masera.com", "password", "x".repeat(73))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCompany_passwordWithinCharLimitButOver72Bytes_returns400WithFieldError() throws Exception {
        // 40 karakter "ş" = 80 byte: karakter sınırını geçer, BCrypt byte sınırını aşar.
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "info@masera.com", "password", "ş".repeat(40))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")));

        assertThat(jdbc.queryForObject("select count(*) from companies", Integer.class)).isZero();
    }

    @Test
    void createCompany_passwordExactly72Bytes_isAccepted() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "info@masera.com", "password", "ş".repeat(36))))
                .andExpect(status().isCreated());
    }

    @Test
    void createCompany_missingPassword_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera", "contactEmail", "info@masera.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("password")));
    }

    @Test
    void createCompany_invalidPhoneFormat_returns400() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "Masera",
                        "contactEmail", "info@masera.com", "password", "password123", "phone", "abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("phone")));
    }

    @Test
    void createCompany_multipleInvalidFields_reportsAllFieldErrors() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "", "contactEmail", "bad", "password", "x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }

    @Test
    void createCompany_invalidRequest_doesNotPersistAnything() throws Exception {
        mockMvc.perform(postJson("/api/companies", map("companyName", "", "contactEmail", "bad", "password", "x")));

        assertThat(jdbc.queryForObject("select count(*) from companies", Integer.class)).isZero();
    }

    @Test
    void createCompany_malformedJson_returns400() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/companies")
                        .contentType(MediaType.APPLICATION_JSON).content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("İstek gövdesi okunamadı."));
    }

    @Test
    void createCompany_missingBody_returns400() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/companies")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCompany_unsupportedContentType_returns415() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/companies")
                        .contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // ---------- GET ----------

    @Test
    void getCompany_returnsCompanyOfAuthenticatedUser() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");
        createCompany("Other Co", "other@example.com");

        mockMvc.perform(get("/api/companies/me").with(asOwner(uuid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(uuid.toString()))
                .andExpect(jsonPath("$.companyName").value("Masera Cafe"));
    }

    @Test
    void getCompany_companyOfJwtDoesNotExist_returns401WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/companies/me").with(jwtOf(UUID.randomUUID(), UUID.randomUUID(), "OWNER")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Kimlik doğrulaması geçersiz."))
                .andExpect(jsonPath("$.path").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void getCompanies_listEndpointIsRemoved_returns405ForAuthenticatedUser() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        // Kullanıcı yalnızca kendi şirketine GET /api/companies/me ile erişir; liste endpoint'i yoktur.
        mockMvc.perform(get("/api/companies").with(asOwner(uuid)))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---------- PUT ----------

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder updateAs(UUID companyUuid, Object body) {
        return put("/api/companies").contentType(MediaType.APPLICATION_JSON).content(json(body)).with(asOwner(companyUuid));
    }

    @Test
    void updateCompany_validRequest_returns200WithUpdatedFields() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(updateAs(uuid, map("companyName", " New Name ", "contactEmail", "New@Mail.com", "phone", "+905559998877")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(uuid.toString()))
                .andExpect(jsonPath("$.companyName").value("New Name"))
                .andExpect(jsonPath("$.contactEmail").value("new@mail.com"))
                .andExpect(jsonPath("$.phone").value("+905559998877"));
    }

    @Test
    void updateCompany_validRequest_persistsChanges() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(updateAs(uuid, map("companyName", "Renamed Co", "contactEmail", "info@masera.com")))
                .andExpect(status().isOk());

        String name = jdbc.queryForObject("select company_name from companies where uuid = ?", String.class, uuid);
        assertThat(name).isEqualTo("Renamed Co");
    }

    @Test
    void updateCompany_onlyChangesAuthenticatedCompany() throws Exception {
        UUID first = createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");

        mockMvc.perform(updateAs(first, map("companyName", "Renamed First", "contactEmail", "first@example.com")))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select company_name from companies where uuid = ?", String.class, second))
                .isEqualTo("Second Company");
    }

    @Test
    void updateCompany_companyUuidInBody_isIgnored() throws Exception {
        UUID first = createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");

        mockMvc.perform(updateAs(first, map("uuid", second, "companyName", "Renamed First", "contactEmail", "first@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(first.toString()));

        assertThat(jdbc.queryForObject("select company_name from companies where uuid = ?", String.class, second))
                .isEqualTo("Second Company");
    }

    @Test
    void updateCompany_keepingOwnEmail_doesNotConflict() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(updateAs(uuid, map("companyName", "Masera Cafe 2", "contactEmail", "info@masera.com")))
                .andExpect(status().isOk());
    }

    @Test
    void updateCompany_doesNotChangeActiveStateOrOwnerUser() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");
        UUID ownerBefore = ownerUserOf(uuid);

        mockMvc.perform(updateAs(uuid, map("companyName", "Masera Cafe 2", "contactEmail", "info@masera.com")))
                .andExpect(jsonPath("$.isActive").value(true));

        assertThat(ownerUserOf(uuid)).isEqualTo(ownerBefore);
    }

    @Test
    void updateCompany_companyOfJwtDoesNotExist_returns401() throws Exception {
        mockMvc.perform(put("/api/companies").contentType(MediaType.APPLICATION_JSON)
                        .content(json(map("companyName", "Masera", "contactEmail", "info@masera.com")))
                        .with(jwtOf(UUID.randomUUID(), UUID.randomUUID(), "OWNER")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateCompany_emailOfAnotherCompany_returns409() throws Exception {
        createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");

        mockMvc.perform(updateAs(second, map("companyName", "Second Company", "contactEmail", "first@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateCompany_phoneOfAnotherCompany_returns409() throws Exception {
        mockMvc.perform(postJson("/api/companies", validCreateBody()));
        UUID second = createCompany("Second Company", "second@example.com");

        mockMvc.perform(updateAs(second, map("companyName", "Second Company", "contactEmail", "second@example.com",
                        "phone", "+905551234567")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateCompany_invalidBody_returns400() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(updateAs(uuid, map("companyName", "", "contactEmail", "bad")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("companyName")))
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("contactEmail")));
    }

    // ---------- DELETE / PATCH activate ----------

    @Test
    void deleteCompany_returns204AndSoftDeletesAuthenticatedCompany() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(delete("/api/companies").with(asOwner(uuid))).andExpect(status().isNoContent());

        Boolean active = jdbc.queryForObject("select is_active from companies where uuid = ?", Boolean.class, uuid);
        assertThat(active).isFalse();
        // Pasif şirketin token'ı artık kabul edilmez (yalnızca yeniden aktifleştirme hariç).
        mockMvc.perform(get("/api/companies/me").with(asOwner(uuid)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteCompany_doesNotAffectOtherCompanies() throws Exception {
        UUID first = createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");

        mockMvc.perform(delete("/api/companies").with(asOwner(first))).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select is_active from companies where uuid = ?", Boolean.class, second)).isTrue();
    }

    @Test
    void deleteCompany_keepsRolesAndUsersOfCompany() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(delete("/api/companies").with(asOwner(uuid)));

        assertThat(jdbc.queryForObject("select count(*) from users where company_id = ?", Integer.class, uuid)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from roles where company_id = ?", Integer.class, uuid)).isEqualTo(1);
    }

    @Test
    void deleteCompany_companyOfJwtDoesNotExist_returns401() throws Exception {
        mockMvc.perform(delete("/api/companies").with(jwtOf(UUID.randomUUID(), UUID.randomUUID(), "OWNER")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activateCompany_inactiveCompany_returns200AndActive() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");
        mockMvc.perform(delete("/api/companies").with(asOwner(uuid)));

        mockMvc.perform(patch("/api/companies/activate").with(asOwner(uuid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void activateCompany_doesNotActivateOtherCompanies() throws Exception {
        UUID first = createCompany("First Company", "first@example.com");
        UUID second = createCompany("Second Company", "second@example.com");
        mockMvc.perform(delete("/api/companies").with(asOwner(first)));
        mockMvc.perform(delete("/api/companies").with(asOwner(second)));

        mockMvc.perform(patch("/api/companies/activate").with(asOwner(first))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select is_active from companies where uuid = ?", Boolean.class, second)).isFalse();
    }

    @Test
    void activateCompany_companyOfJwtDoesNotExist_returns401() throws Exception {
        mockMvc.perform(patch("/api/companies/activate").with(jwtOf(UUID.randomUUID(), UUID.randomUUID(), "OWNER")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Kimlik doğrulama ----------

    @Test
    void companyEndpointsOtherThanRegistration_withoutJwt_return401() throws Exception {
        mockMvc.perform(get("/api/companies/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/companies")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/companies").contentType(MediaType.APPLICATION_JSON)
                .content(json(map("companyName", "Masera", "contactEmail", "info@masera.com")))).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/companies/activate")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/companies")).andExpect(status().isUnauthorized());
    }

    @Test
    void createCompany_withoutJwt_isAllowed() throws Exception {
        mockMvc.perform(postJson("/api/companies", validCreateBody())).andExpect(status().isCreated());
    }

    // ---------- Genel HTTP davranışı ----------

    @Test
    void unsupportedMethodOnCompanies_returns405() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(patch("/api/companies").with(asOwner(uuid)))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unknownRoute_returns404() throws Exception {
        UUID uuid = createCompany("Masera Cafe", "info@masera.com");

        mockMvc.perform(get("/api/does-not-exist").with(asOwner(uuid))).andExpect(status().isNotFound());
    }
}
