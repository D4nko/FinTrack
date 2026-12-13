package pl.engineering;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import pl.engineering.exeptions.InsufficientBalanceException;
import pl.engineering.repository.TransactionRepository;
import pl.engineering.repository.LedgerEntryRepository;
import pl.engineering.service.TransactionService;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class TransactionIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresIntegrationDatabase.configure(registry, "fintrack_transfers");
    }

    private static final String SENDER = "sender@fintrack.test";
    private static final String RECIPIENT = "recipient@fintrack.test";
    private static final String DEMO_PASSWORD = "FinTrackDemo123!";
    @Autowired MockMvc mvc;
    @Autowired TransactionService service;
    @Autowired TransactionRepository transactions;
    @Autowired LedgerEntryRepository ledger;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void resetDemoData() {
        ledger.deleteAll();
        transactions.deleteAll();
        jdbc.update("update account set balance = 100.00 where account_number = 'DEMO-001'");
        jdbc.update("update account set balance = 20.00 where account_number = 'DEMO-002'");
    }

    @Test
    void createsTransferAndExposesBalanceAndHistory() throws Exception {
        mvc.perform(transferRequest().contentType(MediaType.APPLICATION_JSON)
                        .content(body("DEMO-002", "30.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderAccountNumber").value("DEMO-001"))
                .andExpect(jsonPath("$.amount").value(30));
        mvc.perform(get("/api/v1/accounts/DEMO-001").header("Authorization", auth(SENDER, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(70));
        mvc.perform(get("/api/v1/accounts/DEMO-002").header("Authorization", auth(RECIPIENT, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(50));
        mvc.perform(get("/api/v1/transactions/history").header("Authorization", auth(RECIPIENT, DEMO_PASSWORD))
                        .param("minAmount", "30"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/transactions/history").header("Authorization", auth(SENDER, DEMO_PASSWORD)).param("minAmount", "31"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/accounts/DEMO-001/ledger").header("Authorization", auth(SENDER, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].direction").value("DEBIT"))
                .andExpect(jsonPath("$.content[0].amount").value(30));
        mvc.perform(get("/api/v1/accounts/DEMO-002/ledger").header("Authorization", auth(RECIPIENT, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.content[0].amount").value(30));
        mvc.perform(get("/api/v1/accounts/DEMO-002/ledger").header("Authorization", auth(SENDER, DEMO_PASSWORD)))
                .andExpect(status().isNotFound());
        assertThat(ledger.count()).isEqualTo(2);
        mvc.perform(get("/api/v1/users/transactions").header("Authorization", auth(SENDER, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.transactionCount").value(1));
    }

    @Test
    void rejectsInvalidTransfersWithoutChangingData() throws Exception {
        mvc.perform(transferRequest().contentType(MediaType.APPLICATION_JSON)
                .content(body("DEMO-002", "101"))).andExpect(status().isConflict());
        mvc.perform(transferRequest().contentType(MediaType.APPLICATION_JSON)
                .content(body("DEMO-002", "1.001"))).andExpect(status().isBadRequest());
        mvc.perform(transferRequest().contentType(MediaType.APPLICATION_JSON)
                .content(body("DEMO-001", "10"))).andExpect(status().isBadRequest());
        mvc.perform(transferRequest().contentType(MediaType.APPLICATION_JSON)
                .content(body("MISSING", "10"))).andExpect(status().isNotFound());
        assertUnchanged();
    }

    @Test
    void rollsBackWhenDatabaseRejectsHistoryInsert() {
        jdbc.execute("alter table transfers add constraint reject_test_amount check (amount <> 13.00)");
        try {
            assertThatThrownBy(() -> service.transferFunds("DEMO-001", "DEMO-002", new BigDecimal("13.00"), null, SENDER))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
            assertUnchanged();
        } finally {
            jdbc.execute("alter table transfers drop constraint reject_test_amount");
        }
    }

    @Test
    void rollsBackBothBalancesAndTheFirstEntryWhenCreditCannotBeSaved() {
        jdbc.execute("alter table ledger_entry add constraint reject_test_credit check (direction <> 'CREDIT' or amount <> 14.00)");
        try {
            assertThatThrownBy(() -> service.transferFunds("DEMO-001", "DEMO-002", new BigDecimal("14.00"), null, SENDER))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
            assertUnchanged();
        } finally {
            jdbc.execute("alter table ledger_entry drop constraint reject_test_credit");
        }
    }


    @Test
    void concurrentTransfersCannotSpendSameBalanceTwice() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Boolean> transfer = () -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
                try {
                    service.transferFunds("DEMO-001", "DEMO-002", new BigDecimal("80.00"), null, SENDER);
                    return true;
                } catch (InsufficientBalanceException expected) {
                    return false;
                }
            };
            var first = pool.submit(transfer);
            var second = pool.submit(transfer);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotEqualTo(second.get(10, TimeUnit.SECONDS));
            assertThat(balance("DEMO-001")).isEqualByComparingTo("20.00");
            assertThat(balance("DEMO-002")).isEqualByComparingTo("100.00");
            assertThat(transactions.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void retriesReturnOriginalTransferEvenWhenRemainingBalanceIsTooLow() throws Exception {
        var request = transferRequest().header("Idempotency-Key", "order-1")
                .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-002", "80.00"));
        mvc.perform(request).andExpect(status().isCreated());
        int originalId = transactions.findAll().get(0).getId();
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(originalId));
        mvc.perform(transferRequest().header("Idempotency-Key", "order-1")
                .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-002", "70.00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Idempotency-Key already used for a different transfer"));
        assertThat(balance("DEMO-001")).isEqualByComparingTo("20.00");
        assertThat(balance("DEMO-002")).isEqualByComparingTo("100.00");
        assertThat(transactions.count()).isEqualTo(1);
        assertThat(ledger.count()).isEqualTo(2);
    }

    @Test
    void concurrentRequestsWithSameKeyCreateExactlyOneTransfer() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            java.util.concurrent.Callable<TransactionService.TransferResult> transfer = () -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
                return service.transferFunds("DEMO-001", "DEMO-002", new BigDecimal("30"), "shared-key", SENDER);
            };
            var first = pool.submit(transfer);
            var second = pool.submit(transfer);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var a = first.get(10, TimeUnit.SECONDS);
            var b = second.get(10, TimeUnit.SECONDS);
            assertThat(a.transaction().getId()).isEqualTo(b.transaction().getId());
            assertThat(a.replayed()).isNotEqualTo(b.replayed());
            assertThat(balance("DEMO-001")).isEqualByComparingTo("70.00");
            assertThat(balance("DEMO-002")).isEqualByComparingTo("50.00");
            assertThat(transactions.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void invalidIdempotencyKeyDoesNotCreateTransfer() throws Exception {
        mvc.perform(transferRequest().header("Idempotency-Key", "not a valid key")
                .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-002", "10")))
                .andExpect(status().isBadRequest());
        assertUnchanged();
    }

    private void assertUnchanged() {
        assertThat(balance("DEMO-001")).isEqualByComparingTo("100.00");
        assertThat(balance("DEMO-002")).isEqualByComparingTo("20.00");
        assertThat(transactions.count()).isZero();
        assertThat(ledger.count()).isZero();
    }

    private BigDecimal balance(String number) {
        return jdbc.queryForObject("select balance from account where account_number = ?", BigDecimal.class, number);
    }

    private static MockHttpServletRequestBuilder transferRequest() {
        return post("/api/v1/transactions").header("Authorization", auth(SENDER, DEMO_PASSWORD));
    }

    private static String auth(String email, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((email + ":" + password)
                .getBytes(StandardCharsets.UTF_8));
    }

    private String body(String recipient, String amount) {
        return """
                {"senderAccountNumber":"DEMO-001","recipientAccountNumber":"%s","amount":%s}
                """.formatted(recipient, amount);
    }
}
