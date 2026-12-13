package pl.engineering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import pl.engineering.dto.requset.RegisterUserRequest;
import pl.engineering.service.AccountService;
import pl.engineering.service.UserService;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalPersistenceTest {
    @TempDir Path temp;

    @Test
    void keepsAccountAndOwnerAfterFileDatabaseRestart() {
        String email = "persistent@fintrack.test";
        String db = temp.resolve("fintrack").toAbsolutePath().toString().replace('\\', '/');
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
        return new SpringApplicationBuilder(Main.class).profiles("local").run(
                "--server.port=0",
                "--spring.datasource.url=jdbc:h2:file:" + path + ";DB_CLOSE_ON_EXIT=FALSE");
    }
}
