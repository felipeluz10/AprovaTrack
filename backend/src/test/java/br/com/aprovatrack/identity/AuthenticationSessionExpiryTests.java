package br.com.aprovatrack.identity;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies idle-session expiration against the embedded servlet container. */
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

    @Test
    void idleAuthenticatedSessionExpiresAtServletContainerAndProtectedApiReturns401() throws Exception {
        String base = "http://127.0.0.1:" + port;
        CookieManager cookies = new CookieManager();
        cookies.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        HttpResponse<String> csrfResponse = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResponse.statusCode()).isEqualTo(200);
        String csrf = extract(csrfResponse.body(), "\\\"token\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        assertThat(cookies.getCookieStore().getCookies())
                .anySatisfy(cookie -> assertThat(cookie.getName()).isEqualTo("APPROVATRACK_SESSION"));

        HttpResponse<String> bootstrapResponse = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/auth/bootstrap"))
                        .header("Content-Type", "application/json")
                        .header("X-CSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"token":"ct01-expiry-test-bootstrap-secret","email":"expiry@example.test",
                                 "displayName":"Expiry Test","password":"Strong-Test-Password-2026!"}
                                """))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(bootstrapResponse.statusCode()).isEqualTo(201);

        // Bootstrap creates the initial account but deliberately does not authenticate it.
        HttpResponse<String> loginResponse = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                        .header("Content-Type", "application/json")
                        .header("X-CSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"email":"expiry@example.test","password":"Strong-Test-Password-2026!"}
                                """))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(loginResponse.statusCode()).isEqualTo(200);

        HttpResponse<String> authenticated = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/auth/me")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(authenticated.statusCode()).isEqualTo(200);

        // The server-side idle timeout is one second; wait beyond it without touching the session.
        Thread.sleep(2_500);

        HttpResponse<String> expired = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/auth/me")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(expired.statusCode()).isEqualTo(401);

        HttpResponse<String> protectedResource = http.send(
                HttpRequest.newBuilder(URI.create(base + "/api/library/categories")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(protectedResource.statusCode()).isEqualTo(401);
    }

    private static String extract(String body, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(body == null ? "" : body);
        assertThat(matcher.find()).as("expected value in response body").isTrue();
        return matcher.group(1);
    }
}
