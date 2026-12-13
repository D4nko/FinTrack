package pl.engineering;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import pl.engineering.dto.requset.RegisterUserRequest;
import pl.engineering.service.AccountService;
import pl.engineering.service.UserService;


import static org.assertj.core.api.Assertions.assertThat;

class LocalPersistenceTest {


    @Test
    void keepsAccountAndOwnerAfterApplicationRestart() {
        String email = "persistent@fintrack.test";
        String db = PostgresIntegrationDatabase.createDatabase("fintrack_persistence");
        String accountNumber;
        try (var first = start(db)) {
            first.getBean(UserService.class).register(new RegisterUserRequest(
                    "Demo", "Persistent", email, "PersistenceTest123!"));
            accountNumber = first.getBean(AccountService.class).createAccount(email).accountNumber();
        }
        try (var restarted = start(db)) {
            var account = restarted.getBean(AccountService.class).getAccount(accountNumber, email);
            assertThat(account.accountNumber()).isEqualTo(accountNumber);
            assertThat(account.balance()).isEqualByComparingTo("0.00");
        }
    }

    private ConfigurableApplicationContext start(String path) {
        return new SpringApplicationBuilder(Main.class).profiles("postgres").run(
                "--server.port=0",
                "--spring.datasource.url=" + path,
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=",
                "--fintrack.jwt.secret=" + java.util.Base64.getEncoder().encodeToString(new java.security.SecureRandom().generateSeed(32)));
    }
}
