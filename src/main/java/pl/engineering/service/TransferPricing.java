package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pl.engineering.dto.TransferQuote;
import pl.engineering.exeptions.ExchangeRateUnavailableException;
import pl.engineering.model.AccountCurrency;
import pl.engineering.model.NbpRateTable;
import pl.engineering.repository.NbpRateRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class TransferPricing {
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private final NbpRateRepository rates;

    public TransferQuote quote(BigDecimal amount, AccountCurrency source, AccountCurrency target) {
        if (source == target) return calculate(amount, source, target, null);
        LocalDate today = LocalDate.now(WARSAW);
        var table = rates.latest(today).filter(row -> !row.effectiveDate().isBefore(today.minusDays(7)))
                .orElseThrow(ExchangeRateUnavailableException::new);
        return calculate(amount, source, target, table);
    }

    static TransferQuote calculate(BigDecimal amount, AccountCurrency source,
            AccountCurrency target, NbpRateTable table) {
        if (source == target) {
            return new TransferQuote(amount, source, amount, target, null, null, null, null, null);
        }
        BigDecimal sourceRate = table.plnPerUnit(source);
        BigDecimal targetRate = table.plnPerUnit(target);
        if (sourceRate == null || targetRate == null) {
            throw new ExchangeRateUnavailableException();
        }
        BigDecimal credit = amount.multiply(sourceRate).divide(targetRate, 2, RoundingMode.HALF_EVEN);
        if (credit.signum() <= 0 || credit.compareTo(MoneyAmount.MAX) > 0) {
            throw new IllegalArgumentException("Converted amount is outside the allowed range");
        }
        return new TransferQuote(amount, source, credit, target,
                sourceRate.divide(targetRate, 12, RoundingMode.HALF_EVEN),
                table.number(), table.effectiveDate(), sourceRate, targetRate);
    }
}
