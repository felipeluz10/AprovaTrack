package br.com.aprovatrack.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies idle-session expiration against the embedded servlet container,
 * rather than simulating invalidation with MockHttpSession.
 */
@Testcontainers
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.session.timeout=1s",
                "app.security.bootstrap-token=ct01-expiry-test-bootstrap-secret"
        })
class AuthenticationSessionExpiryTests {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("aprovatrack_expiry_test")
            .withUsername("aprovatrack")
            .withPassword("aprovatrack_test");

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate http;

    @Test
    void idleAuthenticatedSessionExpiresAtServletContainerAndProtectedApiReturns401() throws Exception {
        String base = "http://127.0.0.1:" + port;
        ResponseEntity<String> csrfResponse = http.getForEntity(base + "/api/auth/csrf", String.class);
        assertThat(csrfResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        String csrf = extract(csrfResponse.getBody(), "\\\"token\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        String cookie = cookieFrom(csrfResponse);
        assertThat(cookie).contains("APPROVATRACK_SESSION=");

        HttpHeaders bootstrapHeaders = new HttpHeaders();
        bootstrapHeaders.setContentType(MediaType.APPLICATION_JSON);
        bootstrapHeaders.set("Cookie", cookie);
        bootstrapHeaders.set("X-CSRF-TOKEN", csrf);
        HttpEntity<String> bootstrap = new HttpEntity<>("""
                {"token":"ct01-expiry-test-bootstrap-secret","email":"expiry@example.test",
                 "displayName":"Expiry Test","password":"Strong-Test-Password-2026!"}
                """, bootstrapHeaders);
        ResponseEntity<String> bootstrapResponse =
                http.postForEntity(base + "/api/auth/bootstrap", bootstrap, String.class);
        assertThat(bootstrapResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        if (bootstrapResponse.getHeaders().containsKey(HttpHeaders.SET_COOKIE)) {
            cookie = cookieFrom(bootstrapResponse);
        }

        HttpHeaders authenticatedHeaders = new HttpHeaders();
        authenticatedHeaders.set("Cookie", cookie);
        ResponseEntity<String> authenticated =
                http.exchange(base + "/api/auth/me", HttpMethod.GET,
                        new HttpEntity<>(authenticatedHeaders), String.class);
        assertThat(authenticated.getStatusCode()).isEqualTo(HttpStatus.OK);

        // The server-side idle timeout is one second; wait beyond it without touching the session.
        Thread.sleep(2_500);

        ResponseEntity<String> expired =
                http.exchange(base + "/api/auth/me", HttpMethod.GET,
                        new HttpEntity<>(authenticatedHeaders), String.class);
        assertThat(expired.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<String> protectedResource =
                http.exchange(base + "/api/library/categories", HttpMethod.GET,
                        new HttpEntity<>(authenticatedHeaders), String.class);
        assertThat(protectedResource.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static String cookieFrom(ResponseEntity<?> response) {
        String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).as("servlet session cookie").isNotBlank();
        return setCookie.substring(0, setCookie.indexOf(';') >= 0 ? setCookie.indexOf(';') : setCookie.length());
    }

    private static String extract(String body, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(body == null ? "" : body);
        assertThat(matcher.find()).as("expected value in response body").isTrue();
        return matcher.group(1);
    }
}
