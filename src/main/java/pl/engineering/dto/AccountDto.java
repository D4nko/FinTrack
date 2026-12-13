package pl.engineering.dto;

import pl.engineering.model.Account;
import pl.engineering.model.AccountCurrency;

import java.math.BigDecimal;

public record AccountDto(int id, String accountNumber, BigDecimal balance, int userId, AccountCurrency currency) {

    public static AccountDto from(Account account) {
        return new AccountDto(account.getId(), account.getAccountNumber(), account.getBalance(), account.getUser().getId(), account.getCurrency());
    }
}
