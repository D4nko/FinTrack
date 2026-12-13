package pl.engineering.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NbpRateTable(String number, LocalDate effectiveDate, BigDecimal eurPln, BigDecimal usdPln) {
    public BigDecimal plnPerUnit(AccountCurrency currency) {
        return switch (currency) {
            case PLN -> BigDecimal.ONE;
            case EUR -> eurPln;
            case USD -> usdPln;
        };
    }
}
