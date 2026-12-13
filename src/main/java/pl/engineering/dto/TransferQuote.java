package pl.engineering.dto;

import pl.engineering.model.AccountCurrency;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferQuote(BigDecimal amount, AccountCurrency sourceCurrency,
                            BigDecimal targetAmount, AccountCurrency targetCurrency,
                            BigDecimal exchangeRate, String rateTableNumber, LocalDate rateDate,
                            BigDecimal sourcePlnRate, BigDecimal targetPlnRate) {}
