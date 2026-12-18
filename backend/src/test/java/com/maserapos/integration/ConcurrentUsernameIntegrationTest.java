package com.maserapos.integration;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentUsernameIntegrationTest extends AbstractIntegrationTest {

    @Test
    void simultaneousRequestsForCaseVariantsOfOneUsername_createExactlyOneUser() throws Exception {
        UUID company = createCompany("Company A", "a@example.com");
        UUID role = createRole(company, "waiter");
        String[] variants = {"isik", "ISIK", "Isik", "iSiK", "isik", "ISIK"};
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();

        try (var pool = Executors.newFixedThreadPool(variants.length)) {
            for (String username : variants) {
                var request = postJsonAs(company, "/api/users",
                        map("username", username, "password", "password123", "roleUuid", role));
                results.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(request).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from users where company_id = ? and username <> 'owner'",
                Long.class, company)).isEqualTo(1);
    }
}
