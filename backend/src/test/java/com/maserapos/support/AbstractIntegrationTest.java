package com.maserapos.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Tüm katmanları (Controller → Service → Repository → gerçek PostgreSQL) çalıştıran entegrasyon testi tabanı.
 * Her testten önce tablolar temizlenir; testler birbirinden bağımsızdır.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    protected static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE TABLE users, roles, companies CASCADE");
    }

    protected static String json(Object body) {
        return JSON.writeValueAsString(body);
    }

    protected static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    protected JsonNode body(MvcResult result) throws Exception {
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    protected MockHttpServletRequestBuilder postJson(String url, Object body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    // ---------- API üzerinden hazırlık yardımcıları ----------

    /** Company oluşturur (owner rolü ve owner kullanıcısı otomatik oluşur). */
    protected UUID createCompany(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/companies",
                map("companyName", name, "contactEmail", email, "password", "password123")))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Company oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    protected UUID createRole(UUID companyUuid, String name) throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/roles", map("companyUuid", companyUuid, "name", name)))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Role oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    protected UUID createUser(UUID companyUuid, UUID roleUuid, String username) throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/users",
                map("companyUuid", companyUuid, "username", username, "password", "password123", "roleUuid", roleUuid)))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("User oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    protected UUID ownerRoleOf(UUID companyUuid) {
        return jdbc.queryForObject("select uuid from roles where company_id = ? and name = 'owner'", UUID.class, companyUuid);
    }

    protected UUID ownerUserOf(UUID companyUuid) {
        return jdbc.queryForObject("select uuid from users where company_id = ? and username = 'owner'", UUID.class, companyUuid);
    }
}
