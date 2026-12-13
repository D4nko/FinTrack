package pl.engineering;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.sql.DriverManager;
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

    @Test
    void upgradesOldPlnDatabaseWithoutChangingBalancesOrHistory() throws Exception {
        String db = PostgresIntegrationDatabase.createDatabase("fintrack_legacy");
        try (var connection = DriverManager.getConnection(db, "postgres", "");
             var statement = connection.createStatement()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/postgres-schema.sql"));
            statement.executeUpdate("insert into users (email) values ('old@fintrack.test')");
            statement.executeUpdate("insert into account (account_number,balance,user_id) values ('OLD-A',750,1),('OLD-B',450,1)");
            statement.executeUpdate("insert into transfers (amount,transaction_date,sender_id,recipient_id,user_id) values (250,CURRENT_TIMESTAMP,1,2,1)");
            statement.executeUpdate("insert into ledger_entry (transfer_id,account_id,direction,amount) values (1,1,'DEBIT',250),(1,2,'CREDIT',250)");
        }
        try (var upgraded = start(db)) {
            var jdbc = upgraded.getBean(JdbcTemplate.class);
            assertThat(jdbc.queryForObject("select balance from account where account_number='OLD-A'",
                    java.math.BigDecimal.class)).isEqualByComparingTo("750");
            assertThat(jdbc.queryForObject("select currency from account where account_number='OLD-B'",
                    String.class)).isEqualTo("PLN");
            assertThat(jdbc.queryForObject("select target_amount from transfers where id=1",
                    java.math.BigDecimal.class)).isEqualByComparingTo("250");
            assertThat(jdbc.queryForList("select currency from ledger_entry order by id", String.class))
                    .containsExactly("PLN", "PLN");
        }
    }

    @Test
    void upgradesThreeCurrencyDatabaseAndPreservesQuotedTransferAcrossRestarts() throws Exception {
        String db = PostgresIntegrationDatabase.createDatabase("fintrack_legacy_fx");
        try (var connection = DriverManager.getConnection(db, "postgres", "");
             var statement = connection.createStatement()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/postgres-schema.sql"));
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/postgres-fx.sql"));
            statement.executeUpdate("insert into users (email) values ('old@fintrack.test')");
            statement.executeUpdate("insert into account (account_number,balance,user_id,currency) values ('OLD-A',750,1,'PLN'),('OLD-B',50,1,'EUR')");
            statement.executeUpdate("insert into nbp_rate_table values ('OLD-QUOTE',CURRENT_DATE,5.00,4.00)");
            statement.executeUpdate("""
                    insert into transfers (amount,transaction_date,sender_id,recipient_id,user_id,
                        source_currency,target_currency,target_amount,rate_table_number,rate_date,source_pln_rate,target_pln_rate)
                    values (250,CURRENT_TIMESTAMP,1,2,1,'PLN','EUR',50,'OLD-QUOTE',CURRENT_DATE,1,5)
                    """);
            statement.executeUpdate("insert into ledger_entry (transfer_id,account_id,direction,amount,currency) values (1,1,'DEBIT',250,'PLN'),(1,2,'CREDIT',50,'EUR')");
        }
        try (var upgraded = start(db)) {
            var service = upgraded.getBean(AccountService.class);
            service.createAccount("old@fintrack.test", pl.engineering.model.AccountCurrency.CHF);
        }
        try (var restarted = start(db)) {
            var jdbc = restarted.getBean(JdbcTemplate.class);
            assertThat(jdbc.queryForList("select currency from account order by id", String.class))
                    .containsExactly("PLN", "EUR", "CHF");
            assertThat(jdbc.queryForObject("select target_amount from transfers where rate_table_number='OLD-QUOTE'",
                    java.math.BigDecimal.class)).isEqualByComparingTo("50");
            assertThat(jdbc.queryForObject("select gbp_pln from nbp_rate_table where table_number='OLD-QUOTE'",
                    java.math.BigDecimal.class)).isNull();
            assertThat(jdbc.queryForList("select currency from ledger_entry order by id", String.class))
                    .containsExactly("PLN", "EUR");
        }
    }

    private ConfigurableApplicationContext start(String path) {
        return new SpringApplicationBuilder(Main.class).profiles("postgres").run(
                "--server.port=0",
                "--spring.datasource.url=" + path,
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=",
                "--fintrack.fx.refresh-enabled=false",
                "--fintrack.jwt.secret=" + java.util.Base64.getEncoder().encodeToString(new java.security.SecureRandom().generateSeed(32)));
    }
}
