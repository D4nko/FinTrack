package pl.engineering;

import org.springframework.boot.builder.SpringApplicationBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

/** Temporary, loopback-only PostgreSQL demo for a local Postman run. */
public final class DemoServer {
    public static void main(String[] args) throws Exception {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        String url = PostgresIntegrationDatabase.createDatabase("fintrack_demo");
        var context = new SpringApplicationBuilder(Main.class).profiles("demo").run(
                "--server.address=127.0.0.1",
                "--server.port=" + port,
                "--spring.datasource.url=" + url,
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=");
        if (args.length > 1) {
            Path stopSignal = Path.of(args[1]);
            try (context) {
                while (Files.notExists(stopSignal)) Thread.sleep(250);
            } finally {
                PostgresIntegrationDatabase.close();
            }
        }
    }

    private DemoServer() {}
}
