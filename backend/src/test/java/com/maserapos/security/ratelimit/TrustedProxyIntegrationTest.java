package com.maserapos.security.ratelimit;

import com.maserapos.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Gerçek Tomcat ile: istemci IP'sini Tomcat belirlediği için MockMvc bu davranışı gösteremez. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.forward-headers-strategy=native",
        "server.tomcat.remoteip.internal-proxies=127\\\\.0\\\\.0\\\\.1|0:0:0:0:0:0:0:1|::1"})
class TrustedProxyIntegrationTest extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    private int login(String forwardedFor) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .header("X-Forwarded-For", forwardedFor)
                    .POST(HttpRequest.BodyPublishers.ofString(json(map("identifier", "x@example.com", "password", "wrong-password"))))
                    .build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }

    @Test
    void behindTrustedProxy_addressAddedByProxyIsUsed_andClientSuppliedPrefixIsIgnored() throws Exception {
        // Proxy, gerçek adresi başlığın sonuna ekler; soldaki değerleri istemci uydurabilir.
        for (int i = 0; i < 5; i++) {
            assertThat(login("10.9.8." + i + ", 203.0.113.7")).isEqualTo(401);
        }
        assertThat(login("198.51.100.1, 203.0.113.7")).isEqualTo(429);
        assertThat(login("203.0.113.7, 203.0.113.8")).isEqualTo(401);
    }
}
