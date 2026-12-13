package pl.engineering.service;

import org.junit.jupiter.api.Test;
import pl.engineering.model.AccountCurrency;
import pl.engineering.model.NbpRateTable;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

class TransferPricingTest {
    @Test
    void usesBothRawRatesForEurToUsd() {
        var table = table("4.30", "4.00");
        var quote = TransferPricing.calculate(new BigDecimal("50.00"), AccountCurrency.EUR, AccountCurrency.USD, table);
        assertThat(quote.targetAmount()).isEqualByComparingTo("53.75");
        assertThat(quote.exchangeRate()).isEqualByComparingTo("1.075");
    }

    @Test
    void roundsOnlyCreditAndUsesHalfEven() {
        var table = table("8.00", "4.00");
        assertThat(TransferPricing.calculate(new BigDecimal("1.00"), AccountCurrency.PLN, AccountCurrency.EUR, table)
                .targetAmount()).isEqualByComparingTo("0.12");
        assertThat(TransferPricing.calculate(new BigDecimal("1.08"), AccountCurrency.PLN, AccountCurrency.EUR, table)
                .targetAmount()).isEqualByComparingTo("0.14");
        assertThatThrownBy(() -> TransferPricing.calculate(new BigDecimal("0.01"),
                AccountCurrency.PLN, AccountCurrency.EUR, table)).isInstanceOf(IllegalArgumentException.class);
    }

    private NbpRateTable table(String eur, String usd) {
        return new NbpRateTable("001/A/NBP/2024", LocalDate.of(2024, 1, 2),
                new BigDecimal(eur), new BigDecimal(usd), null, null);
    }
}
