package pl.engineering.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import pl.engineering.model.AccountCurrency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
public class TransactionDto {
    private Integer id;
    private BigDecimal amount;
    private LocalDateTime transactionDate;
    private String senderAccountNumber;
    private String recipientAccountNumber;
    private BigDecimal targetAmount;
    private AccountCurrency sourceCurrency;
    private AccountCurrency targetCurrency;
    private BigDecimal exchangeRate;
    private String rateTableNumber;
    private LocalDate rateDate;
}
