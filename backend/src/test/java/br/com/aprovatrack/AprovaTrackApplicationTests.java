package br.com.aprovatrack;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest
class AprovaTrackApplicationTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("aprovatrack_test")
            .withUsername("aprovatrack")
            .withPassword("aprovatrack_test");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void contextLoads() {
        assertThat(jdbcTemplate).isNotNull();
    }

    @Test
    void connectsToPostgreSql18() {
        String serverVersion = jdbcTemplate.queryForObject("SHOW server_version", String.class);

        assertThat(serverVersion).startsWith("18.");
        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
    }

    @Test
    void appliesInitialFlywayMigration() {
        String schema = jdbcTemplate.queryForObject(
                "SELECT schema_name FROM information_schema.schemata WHERE schema_name = 'app'",
                String.class
        );

        assertThat(schema).isEqualTo("app");
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("1");
    }
}
