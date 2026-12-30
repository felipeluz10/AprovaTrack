package br.com.aprovatrack.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Negative authentication and session-security cases for P0 acceptance criterion CT01.
 * Uses an isolated PostgreSQL database so the bootstrap flow is deterministic.
 */
@Testcontainers
@SpringBootTest(properties = "app.security.bootstrap-token=ct01-test-bootstrap-secret")
@AutoConfigureMockMvc
class AuthenticationSecurityTests {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("aprovatrack_auth_test")
            .withUsername("aprovatrack")
            .withPassword("aprovatrack_test");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    private String csrfTokenFrom(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\"token\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")
                .matcher(body);
        assertThat(matcher.find()).as("CSRF response contains a token").isTrue();
        return matcher.group(1);
    }

    @Test
    void rejectsAnonymousAccessAndStateChangingRequestsWithoutValidCsrf() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nobody@example.test","password":"some-password"}
                                """))
                .andExpect(status().isForbidden());

        MvcResult csrfResult = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String csrfToken = csrfTokenFrom(csrfResult);

        mvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", "deliberately-invalid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nobody@example.test","password":"some-password"}
                                """))
                .andExpect(status().isForbidden());

        Integer usersBeforeRejectedBootstrap = jdbc.queryForObject("SELECT COUNT(*) FROM app.user_account", Integer.class);
        mvc.perform(post("/api/auth/bootstrap")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"wrong-bootstrap-token","email":"owner@example.test",
                                 "displayName":"Owner","password":"Strong-Test-Password-2026!"}
                                """))
                .andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.user_account", Integer.class))
                .isEqualTo(usersBeforeRejectedBootstrap);
    }

    @Test
    void validatesCredentialsRotatesSessionAndInvalidatesItOnLogout() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String csrfToken = csrfTokenFrom(csrfResult);

        mvc.perform(post("/api/auth/bootstrap")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"ct01-test-bootstrap-secret","email":"owner@example.test",
                                 "displayName":"Owner","password":"Strong-Test-Password-2026!"}
                                """))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"owner@example.test","password":"incorrect-password"}
                                """))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","password":"incorrect-password"}
                                """))
                .andExpect(status().isBadRequest());

        String preAuthenticationSessionId = session.getId();
        MvcResult loginResult = mvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"OWNER@example.test","password":"Strong-Test-Password-2026!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(authenticatedSession).isNotNull();
        assertThat(authenticatedSession.getId()).isNotEqualTo(preAuthenticationSessionId);

        mvc.perform(get("/api/auth/me").session(authenticatedSession))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout")
                        .session(authenticatedSession)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // A rejected logout must not silently discard the authenticated session.
        mvc.perform(get("/api/auth/me").session(authenticatedSession))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout")
                        .session(authenticatedSession)
                        .header("X-CSRF-TOKEN", csrfToken))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/library/categories"))
                .andExpect(status().isUnauthorized());
    }
}
