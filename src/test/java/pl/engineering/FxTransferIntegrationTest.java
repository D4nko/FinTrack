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
import pl.engineering.model.NbpRateTable;
import pl.engineering.repository.NbpRateRepository;
import pl.engineering.service.JwtTokenService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class FxTransferIntegrationTest {
    static final String ORIGINAL = "1/A/NBP/TEST";
    static final String NEWER = "2/A/NBP/TEST";
    static final String SENDER = "sender@fintrack.test";
    static final String RECIPIENT = "recipient@fintrack.test";
    static final String QUOTE = "/api/v1/transactions/quote";
    static final String TRANSFER = "/api/v1/transactions";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresIntegrationDatabase.configure(registry, "fintrack_fx");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired NbpRateRepository rates;
    @Autowired JwtTokenService tokens;

    @BeforeEach
    void seed() {
        jdbc.update("delete from ledger_entry");
        jdbc.update("delete from transfers");
        jdbc.update("delete from nbp_rate_table");
        jdbc.update("update account set balance = 1000 where account_number = 'DEMO-001'");
        jdbc.update("update account set balance = 0 where account_number in ('DEMO-EUR','DEMO-USD','DEMO-GBP','DEMO-CHF')");
        rates.insert(new NbpRateTable(ORIGINAL, today().minusDays(1), new BigDecimal("4.30"), new BigDecimal("4.00"), null, null));
    }

    @Test
    void previewsAndSettlesWithSeparateCurrencyLedgerEntries() throws Exception {
        mvc.perform(post(QUOTE).header("Authorization", auth(SENDER)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DEMO-001", "DEMO-EUR", "430", null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.targetAmount").value(100))
                .andExpect(jsonPath("$.rateTableNumber").value(ORIGINAL));
        expectBalances("1000", "0");
        var request = post(TRANSFER).header("Authorization", auth(SENDER)).header("Idempotency-Key", "fx-1")
                .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-001", "DEMO-EUR", "430", ORIGINAL));
        mvc.perform(request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceCurrency").value("PLN")).andExpect(jsonPath("$.targetCurrency").value("EUR"))
                .andExpect(jsonPath("$.amount").value(430)).andExpect(jsonPath("$.targetAmount").value(100));
        expectBalances("570", "100");
        mvc.perform(get("/api/v1/accounts/DEMO-EUR/ledger").header("Authorization", auth(RECIPIENT)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].currency").value("EUR"))
                .andExpect(jsonPath("$.content[0].amount").value(100));
        mvc.perform(get("/api/v1/accounts/DEMO-001/ledger").header("Authorization", auth(SENDER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].currency").value("PLN"))
                .andExpect(jsonPath("$.content[0].amount").value(430));

        rates.insert(new NbpRateTable(NEWER, today(), new BigDecimal("5.00"), new BigDecimal("4.00"), null, null));
        mvc.perform(request).andExpect(status().isOk())
                .andExpect(jsonPath("$.targetAmount").value(100)).andExpect(jsonPath("$.rateTableNumber").value(ORIGINAL));
        mvc.perform(post(TRANSFER).header("Authorization", auth(SENDER)).header("Idempotency-Key", "fx-2")
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-001", "DEMO-EUR", "430", ORIGINAL)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EXCHANGE_RATE_CHANGED"));
        expectBalances("570", "100");
        assertThat(jdbc.queryForObject("select count(*) from transfers", Long.class)).isEqualTo(1);
    }

    @Test
    void crossesEurAndUsdThroughBothRatesAndCanCreateUsdAccount() throws Exception {
        mvc.perform(post("/api/v1/accounts").header("Authorization", auth(SENDER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"USD\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.balance").value(0));
        mvc.perform(post("/api/v1/accounts").header("Authorization", auth(SENDER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"JPY\"}"))
                .andExpect(status().isBadRequest());
        jdbc.update("update account set balance = 50 where account_number = 'DEMO-EUR'");
        mvc.perform(post(TRANSFER).header("Authorization", auth(RECIPIENT)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DEMO-EUR", "DEMO-USD", "50", ORIGINAL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.targetAmount").value(53.75)).andExpect(jsonPath("$.targetCurrency").value("USD"));
        assertThat(balance("DEMO-EUR")).isEqualByComparingTo("0");
        assertThat(balance("DEMO-USD")).isEqualByComparingTo("53.75");
    }

    @Test
    void unavailableNbpRatesBlockFxButNotSameCurrencyTransfers() throws Exception {
        var request = post(QUOTE).header("Authorization", auth(SENDER)).contentType(MediaType.APPLICATION_JSON)
                .content(body("DEMO-001", "DEMO-EUR", "10", null));
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.rateTableNumber").value(ORIGINAL));
        jdbc.update("update nbp_rate_table set effective_date = ?", today().minusDays(8));
        mvc.perform(request).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("EXCHANGE_RATE_UNAVAILABLE"));
        mvc.perform(post(TRANSFER).header("Authorization", auth(SENDER)).header("Idempotency-Key", "missing-rate")
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO-001", "DEMO-EUR", "10", ORIGINAL)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("EXCHANGE_RATE_UNAVAILABLE"));
        expectBalances("1000", "0");
        assertThat(jdbc.queryForObject("select count(*) from transfers", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from ledger_entry", Long.class)).isZero();
        mvc.perform(post(TRANSFER).header("Authorization", auth(SENDER)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DEMO-001", "DEMO-002", "10", null)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.targetAmount").value(10));
    }

    @Test
    void enrichesLegacyRatesAndSettlesGbpToChfWithoutOverwritingPublishedRates() throws Exception {
        jdbc.update("update account set balance = 90 where account_number = 'DEMO-GBP'");
        var quote = post(QUOTE).header("Authorization", auth(RECIPIENT)).contentType(MediaType.APPLICATION_JSON)
                .content(body("DEMO-GBP", "DEMO-CHF", "90", null));
        mvc.perform(quote).andExpect(status().isServiceUnavailable());
        assertThat(balance("DEMO-GBP")).isEqualByComparingTo("90");

        var date = today().minusDays(1);
        rates.insert(new NbpRateTable(ORIGINAL, date, new BigDecimal("4.31"), new BigDecimal("4.00"),
                new BigDecimal("5.20"), new BigDecimal("4.50")));
        mvc.perform(quote).andExpect(status().isServiceUnavailable());
        rates.insert(new NbpRateTable(ORIGINAL, date, new BigDecimal("4.30"), new BigDecimal("4.00"),
                new BigDecimal("5.20"), new BigDecimal("4.50")));
        rates.insert(new NbpRateTable(ORIGINAL, date, new BigDecimal("4.30"), new BigDecimal("4.00"),
                new BigDecimal("6.00"), new BigDecimal("4.50")));
        mvc.perform(quote).andExpect(status().isOk()).andExpect(jsonPath("$.targetAmount").value(104))
                .andExpect(jsonPath("$.rateTableNumber").value(ORIGINAL));
        mvc.perform(post(TRANSFER).header("Authorization", auth(RECIPIENT)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DEMO-GBP", "DEMO-CHF", "90", ORIGINAL)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sourceCurrency").value("GBP"))
                .andExpect(jsonPath("$.targetCurrency").value("CHF")).andExpect(jsonPath("$.targetAmount").value(104));
        assertThat(balance("DEMO-GBP")).isEqualByComparingTo("0");
        assertThat(balance("DEMO-CHF")).isEqualByComparingTo("104");
        mvc.perform(get("/api/v1/accounts/DEMO-CHF/ledger").header("Authorization", auth(RECIPIENT)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].currency").value("CHF"))
                .andExpect(jsonPath("$.content[0].amount").value(104));
    }

    private String auth(String email) {
        return "Bearer " + tokens.issue(email).accessToken();
    }

    private void expectBalances(String pln, String eur) {
        assertThat(balance("DEMO-001")).isEqualByComparingTo(pln);
        assertThat(balance("DEMO-EUR")).isEqualByComparingTo(eur);
    }

    private BigDecimal balance(String account) {
        return jdbc.queryForObject("select balance from account where account_number = ?", BigDecimal.class, account);
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Warsaw"));
    }

    private static String body(String sender, String recipient, String amount, String number) {
        String base = """
                {"senderAccountNumber":"%s","recipientAccountNumber":"%s","amount":"%s"
                """.formatted(sender, recipient, amount).strip();
        return number == null ? base + "}" : base + ",\"rateTableNumber\":\"" + number + "\"}";
    }
}
