package com.maserapos.support;

import com.maserapos.security.ratelimit.LoginRateLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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
    @Autowired
    private LoginRateLimiter loginRateLimiter;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        // Önce ve sonra temizlenir: entegrasyon testleri commit eder, kalan veri sınıf sıralamasına bağlı
        // olarak rollback eden repository testlerini (benzersiz alanlar) bozmamalıdır.
        // Giriş sayaçları bellektedir ve context testler arasında paylaşılır.
        ((Map<?, ?>) ReflectionTestUtils.getField(loginRateLimiter, "counters")).clear();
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

    // ---------- Kimlik doğrulama yardımcıları ----------
    // JwtAuthenticationToken üretir: CurrentUserService sub / companyId claim'lerini buradan okur.

    protected static RequestPostProcessor jwtOf(UUID userUuid, UUID companyUuid, String role) {
        return jwtOf(userUuid, companyUuid, role, 0);
    }

    private static RequestPostProcessor jwtOf(UUID userUuid, UUID companyUuid, String role, int tokenVersion) {
        return jwt()
                .jwt(token -> token
                        .subject(userUuid.toString())
                        .claim("companyId", companyUuid.toString())
                        .claim("role", role)
                        .claim("tokenVersion", tokenVersion))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Verilen şirketin owner kullanıcısı olarak kimlik doğrulanmış istek. */
    protected RequestPostProcessor asOwner(UUID companyUuid) {
        return jwtOf(ownerUserOf(companyUuid), companyUuid, "OWNER");
    }

    /** Veritabanındaki kullanıcının gerçek şirketi ve rolüyle kimlik doğrulanmış istek. */
    protected RequestPostProcessor asUser(UUID userUuid) {
        Map<String, Object> row = jdbc.queryForMap(
                "select u.company_id, u.token_version, r.name from users u join roles r on r.uuid = u.role_id where u.uuid = ?", userUuid);
        return jwtOf(userUuid, (UUID) row.get("company_id"), (String) row.get("name"), (Integer) row.get("token_version"));
    }

    protected MockHttpServletRequestBuilder postJsonAs(UUID companyUuid, String url, Object body) {
        return postJson(url, body).with(asOwner(companyUuid));
    }

    // ---------- API üzerinden hazırlık yardımcıları ----------

    /** Company oluşturur (OWNER rolü ve owner kullanıcısı otomatik oluşur). Şirket kaydı herkese açıktır. */
    protected UUID createCompany(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(postJson("/api/companies",
                map("companyName", name, "contactEmail", email, "password", "password123")))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Company oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    /** Rolü, verilen şirketin owner kullanıcısı adına oluşturur. */
    protected UUID createRole(UUID companyUuid, String name) throws Exception {
        MvcResult result = mockMvc.perform(postJsonAs(companyUuid, "/api/roles", map("name", name)))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Role oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    /** Kullanıcıyı, verilen şirketin owner kullanıcısı adına oluşturur. */
    protected UUID createUser(UUID companyUuid, UUID roleUuid, String username) throws Exception {
        MvcResult result = mockMvc.perform(postJsonAs(companyUuid, "/api/users",
                map("username", username, "password", "password123", "roleUuid", roleUuid)))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new IllegalStateException("User oluşturulamadı: " + result.getResponse().getContentAsString());
        }
        return UUID.fromString(body(result).get("uuid").asString());
    }

    protected ResultActions setRolePermissions(UUID companyUuid, UUID roleUuid, String... codes) throws Exception {
        return mockMvc.perform(put("/api/roles/{uuid}/permissions", roleUuid).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("permissions", codes))).with(asOwner(companyUuid)));
    }

    protected ResultActions setUserPermissions(UUID companyUuid, UUID userUuid, List<String> grants, List<String> denies)
            throws Exception {
        return mockMvc.perform(put("/api/users/{uuid}/permissions", userUuid).contentType(MediaType.APPLICATION_JSON)
                .content(json(map("grants", grants, "denies", denies))).with(asOwner(companyUuid)));
    }

    protected UUID ownerRoleOf(UUID companyUuid) {
        return jdbc.queryForObject("select uuid from roles where company_id = ? and name = 'OWNER'", UUID.class, companyUuid);
    }

    protected UUID ownerUserOf(UUID companyUuid) {
        return jdbc.queryForObject("select uuid from users where company_id = ? and username = 'owner'", UUID.class, companyUuid);
    }
}
