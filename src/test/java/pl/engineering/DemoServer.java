package pl.engineering;

import org.springframework.boot.builder.SpringApplicationBuilder;

/** Temporary, loopback-only PostgreSQL demo for a local Postman run. */
public final class DemoServer {
    public static void main(String[] args) {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        String url = PostgresIntegrationDatabase.createDatabase("fintrack_demo");
        new SpringApplicationBuilder(Main.class).profiles("demo").run(
                "--server.address=127.0.0.1",
                "--server.port=" + port,
                "--spring.datasource.url=" + url,
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=");
    }

    private DemoServer() {}
}
