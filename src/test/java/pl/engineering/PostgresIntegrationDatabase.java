package pl.engineering;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.sql.SQLException;

final class PostgresIntegrationDatabase {
    private static final EmbeddedPostgres POSTGRES = start();

    static String createDatabase(String name) {
        if (!name.matches("[a-z_]+")) throw new IllegalArgumentException("Invalid test database name");
        try (var connection = POSTGRES.getPostgresDatabase().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
            return POSTGRES.getJdbcUrl("postgres", name);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot create isolated test database", e);
        }
    }

    static void configure(DynamicPropertyRegistry registry, String database) {
        String url = createDatabase(database);
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
        registry.add("fintrack.fx.refresh-enabled", () -> "false");
    }

    private static EmbeddedPostgres start() {
        try {
            return EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start native PostgreSQL test server", e);
        }
    }

    static void close() throws IOException {
        POSTGRES.close();
    }

    private PostgresIntegrationDatabase() {}
}
